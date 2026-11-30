package com.chatsystem.admin;

import com.chatsystem.shared.mock.*;
import com.chatsystem.shared.mock.service.*;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.session.UserSession;

/** One administrator application's independent process-local state graph. */
public final class AdminApplicationContext {
    private final MockDataStore store = MockFixtures.createStore();
    private final AuthService auth;
    private final UserSession session;
    private final AdminService admin = new InMemoryAdminService(store);
    private final GroupService groups;
    private final ReportService reports;

    public AdminApplicationContext() {
        this(new com.chatsystem.shared.remote.RemoteAuthService(
                com.chatsystem.shared.network.ApiClient.configured(), com.chatsystem.shared.ui.AccountTasks::publish, true));
    }

    AdminApplicationContext(AuthService auth) {
        this.auth = auth;
        session = auth.getSession();
        groups = new InMemoryGroupService(store, session);
        reports = new InMemoryReportService(store, session);
    }
    public AuthService auth() { return auth; }
    public UserSession session() { return session; }
    public MockDataStore store() { return store; }
    public AdminService admin() { return admin; }
    public GroupService groups() { return groups; }
    public ReportService reports() { return reports; }
}
