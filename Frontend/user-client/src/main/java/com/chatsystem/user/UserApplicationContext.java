package com.chatsystem.user;

import com.chatsystem.shared.mock.MockDataStore;
import com.chatsystem.shared.mock.MockFixtures;
import com.chatsystem.shared.mock.service.*;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.remote.RemoteAuthService;
import com.chatsystem.shared.remote.RemoteProfileService;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.session.UserSession;

/** One user application's independent, process-local service graph. */
public final class UserApplicationContext {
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

    private UserApplicationContext(ApiClient client) {
        this(client, new RemoteAuthService(client, com.chatsystem.shared.ui.AccountTasks::publish));
    }

    private UserApplicationContext(ApiClient client, RemoteAuthService auth) {
        this(MockFixtures.createStore(), auth, new RemoteProfileService(client, auth::getToken, auth.getSession()::getCurrentUser));
    }

    UserApplicationContext(MockDataStore store, AuthService auth, ProfileService profiles) {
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
}
