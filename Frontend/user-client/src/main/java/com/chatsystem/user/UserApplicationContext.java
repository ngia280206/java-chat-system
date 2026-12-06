package com.chatsystem.user;

import com.chatsystem.shared.crypto.DeviceKeyStore;
import com.chatsystem.shared.remote.RemoteDevices;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.scene.control.Alert;
import javafx.scene.control.TextInputDialog;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import com.chatsystem.shared.mock.MockDataStore;
import com.chatsystem.shared.mock.MockFixtures;
import com.chatsystem.shared.mock.service.*;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.network.ClientSyncService;
import com.chatsystem.shared.remote.RemoteSocialService;
import com.chatsystem.shared.remote.RemoteChatService;
import com.chatsystem.shared.remote.RemoteGroupService;
import com.chatsystem.shared.remote.RemoteAuthService;
import com.chatsystem.shared.remote.RemoteProfileService;
import com.chatsystem.shared.remote.RemoteReportService;
import com.chatsystem.shared.remote.RemoteAssistantService;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.session.UserSession;

/** One user application's independent, process-local service graph. */
public final class UserApplicationContext implements AutoCloseable {
    private final ApiClient client;
    private final ClientSyncService sync;
    private final RemoteDevices devices;
    private Alert deviceWarning;
    private boolean closed;
    private final MockDataStore store;
    private final AuthService auth;
    private final UserSession session;
    private final ProfileService profiles;
    private final SettingsService settings;
    private final SocialService social;
    private final GroupService groups;
    private final ChatService chat;
    private final ReportService reports;
    private final AdminService admin;
    private final AssistantService assistant;

    public UserApplicationContext() { this(ApiClient.configured()); }

    public UserApplicationContext(ApiClient client) {
        this.client = client;
        store = MockFixtures.createStore();
        var remoteAuth = new RemoteAuthService(client, com.chatsystem.shared.ui.AccountTasks::publish);
        auth = remoteAuth;
        session = auth.getSession();
        profiles = new RemoteProfileService(client, remoteAuth::getToken, session::getCurrentUser);
        var remoteSocial = new RemoteSocialService(client, remoteAuth::getToken, com.chatsystem.shared.ui.AccountTasks::publish);
        devices = new RemoteDevices(new DeviceKeyStore(), this::confirmDevice);
        var remoteChat = new RemoteChatService(client, remoteAuth::getToken, remoteSocial,
                com.chatsystem.shared.ui.AccountTasks::publish, () -> session.getCurrentUser() == null ? 0 : session.getCurrentUser().getId(), devices);
        var remoteGroups = new RemoteGroupService(client, remoteAuth::getToken, com.chatsystem.shared.ui.AccountTasks::publish, remoteSocial, remoteChat);
        social = remoteSocial; chat = remoteChat; groups = remoteGroups;
        settings = new InMemorySettingsService(store, session);
        var remoteReports = new RemoteReportService(client, remoteAuth::getToken, AccountTasks::publish);
        var remoteAssistant = new RemoteAssistantService(client, remoteAuth::getToken, AccountTasks::publish);
        remoteReports.onUnauthorized(remoteAuth::expireSession);
        remoteAssistant.onUnauthorized(remoteAuth::expireSession);
        reports = remoteReports;
        admin = new InMemoryAdminService(store);
        assistant = remoteAssistant;
        sync = new ClientSyncService(client, remoteAuth::getToken, remoteSocial, remoteChat, remoteGroups);
        sync.onUnauthorized(remoteAuth::expireSession);
        session.currentUserProperty().addListener((observable, before, user) -> {
            if (closed) return;
            dismissDeviceWarning();
            devices.clear();
            if (before != null) remoteReports.clear();
            if (user == null) sync.stop();
            else {
                String token = remoteAuth.getToken();
                devices.signedIn(token, user.getId());
                sync.start();
                CompletableFuture.runAsync(() -> verifyLoginDevice(remoteGroups, token));
                remoteSocial.rememberUser(user);
            }
        });
    }

    private void verifyLoginDevice(RemoteGroupService groups, String token) {
        String reason;
        try {
            var verification = groups.withSession(token, groups::deviceIdentity);
            if (verification.isSuccess()) return;
            reason = verification.errors().get(0).message();
        } catch (IOException e) {
            reason = e.getMessage();
        }
        String message = reason + "\nMở Group management → My device fingerprint để thử xác minh lại.";
        AccountTasks.publish(() -> {
            if (closed || !token.equals(groups.sessionToken())) return;
            deviceWarning = new Alert(Alert.AlertType.WARNING);
            deviceWarning.setTitle("Xác minh thiết bị");
            deviceWarning.setHeaderText("Chưa xác minh được thiết bị cho tin nhắn mã hóa");
            deviceWarning.setContentText(message);
            deviceWarning.setOnHidden(event -> deviceWarning = null);
            deviceWarning.show();
        });
    }

    private void dismissDeviceWarning() {
        if (deviceWarning != null) deviceWarning.close();
    }

    private boolean confirmDevice(long account, long device, String fingerprint) {
        AtomicBoolean confirmed = new AtomicBoolean();
        AccountTasks.publish(() -> {
            var dialog = new TextInputDialog();
            dialog.setTitle("Verify device fingerprint");
            dialog.setHeaderText("Account #" + account + " · Device #" + device);
            dialog.setContentText("Enter the SHA-256 fingerprint the owner shared through another channel:");
            dialog.showAndWait().ifPresent(value -> {
                String entered = value.replaceAll("[\\s:-]", "");
                confirmed.set(fingerprint.replace(":", "").equalsIgnoreCase(entered));
            });
        });
        return confirmed.get();
    }

    UserApplicationContext(MockDataStore store, AuthService auth, ProfileService profiles) {
        client = null;
        devices = null;
        sync = null;
        this.store = store;
        this.auth = auth;
        this.session = auth.getSession();
        this.profiles = profiles;
        settings = new InMemorySettingsService(store, session);
        social = new InMemorySocialService(store, session);
        groups = new InMemoryGroupService(store, session);
        chat = new InMemoryChatService(store, session);
        reports = new InMemoryReportService(store, session);
        admin = new InMemoryAdminService(store);
        assistant = new PredefinedAssistantService(chat);
    }

    public MockDataStore store() { return store; }
    public AuthService auth() { return auth; }
    public UserSession session() { return session; }
    public ProfileService profiles() { return profiles; }
    public SettingsService settings() { return settings; }
    public SocialService social() { return social; }
    public GroupService groups() { return groups; }
    public ChatService chat() { return chat; }
    public ReportService reports() { return reports; }
    public AdminService admin() { return admin; }
    public AssistantService assistant() { return assistant; }
    public ClientSyncService sync() { return sync; }
    @Override public void close() {
        closed = true;
        dismissDeviceWarning();
        if (devices != null) devices.clear();
        if (sync != null) sync.close();
        if (reports instanceof RemoteReportService remote) { remote.clear(); remote.close(); }
        if (assistant instanceof RemoteAssistantService remote) remote.close();
        if (client != null) client.cancelPending();
    }
}
