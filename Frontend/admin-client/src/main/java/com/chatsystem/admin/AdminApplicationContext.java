package com.chatsystem.admin;

import com.chatsystem.shared.mock.*;
import com.chatsystem.shared.mock.service.*;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.remote.*;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.shared.ui.AccountTasks;

public final class AdminApplicationContext implements AutoCloseable {
    private final MockDataStore store;
    private EntityService entities = EntityService.unavailableService();
    private String resourcePrefix = "";
    public EntityService entities() { return entities; }
    public String resourcePrefix() { return resourcePrefix; }
    public static AdminApplicationContext demo(MockDataStore store) { return demo(store, ""); }
    public static AdminApplicationContext demo(MockDataStore store, String prefix) {
        var context = new AdminApplicationContext(FxMockServices.onFx(AuthService.class, new InMemoryAuthService(store)), null, store);
        context.entities = new InMemoryEntityService(store, context.session, new com.chatsystem.shared.session.IdentityScope());
        context.resourcePrefix = prefix; return context;
    }
    private final AuthService auth;
    private final UserSession session;
    private final AdminService admin;
    private final GroupService groups;
    private final ReportService reports;
    private final ApiClient client;

    public AdminApplicationContext() { this(ApiClient.configured()); }

    public AdminApplicationContext(ApiClient client) {
        this(new RemoteAuthService(client, AccountTasks::publish, true), client);
    }

    AdminApplicationContext(AuthService auth) { this(auth, null); }

    private AdminApplicationContext(AuthService auth, ApiClient client) { this(auth, client, MockFixtures.createStore()); }
    private AdminApplicationContext(AuthService auth, ApiClient client, MockDataStore store) {
        this.store = store;
        this.auth = auth;
        this.client = client;
        session = auth.getSession();
        groups = new InMemoryGroupService(store, session);
        if (client == null) {
            admin = new InMemoryAdminService(store);
            reports = new InMemoryReportService(store, session);
        } else {
            RemoteAuthService remoteAuth = (RemoteAuthService) auth;
            RemoteAdminService remoteAdmin = new RemoteAdminService(client, remoteAuth::getToken, AccountTasks::publish);
            RemoteReportService remoteReports = new RemoteReportService(client, remoteAuth::getToken, AccountTasks::publish);
            var remoteEntities = new RemoteEntityService(client, remoteAuth::getToken, AccountTasks::publish,
                    () -> session.getCurrentUser() == null ? 0 : session.getCurrentUser().getId(), null);
            remoteEntities.onUnauthorized(remoteAuth::expireSession);
            entities = remoteEntities;
            remoteAdmin.onUnauthorized(remoteAuth::expireSession);
            remoteReports.onUnauthorized(remoteAuth::expireSession);
            admin = remoteAdmin; reports = remoteReports;
            session.currentUserProperty().addListener((observable, before, user) -> {
                if (before != null) { remoteAdmin.clear(); remoteReports.clear(); remoteEntities.clear(); }
            });
        }
    }

    public AuthService auth() { return auth; }
    public UserSession session() { return session; }
    public MockDataStore store() { return store; }
    public AdminService admin() { return admin; }
    public GroupService groups() { return groups; }
    public ReportService reports() { return reports; }

    @Override public void close() {
        entities.close();
        if (admin instanceof RemoteAdminService remote) { remote.clear(); remote.close(); }
        if (reports instanceof RemoteReportService remote) { remote.clear(); remote.close(); }
        if (groups instanceof InMemoryGroupService local) local.close();
        if (reports instanceof InMemoryReportService local) local.close();
        if (admin instanceof InMemoryAdminService local) local.close();
        if (client != null) client.cancelPending();
    }
}
