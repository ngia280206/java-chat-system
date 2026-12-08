package com.chatsystem.shared.remote;

import java.io.IOException;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.*;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.service.ReportService.ReportSort;
import com.chatsystem.shared.validation.*;
import javafx.beans.property.*;
import javafx.collections.*;

public final class RemoteAdminService extends RemoteService implements AdminService {
    private final ObservableList<UserAccount> users = FXCollections.observableArrayList();
    private final ObservableList<Conversation> groups = FXCollections.observableArrayList();
    private final ObservableList<SpamReport> reports = FXCollections.observableArrayList(
            r -> new javafx.beans.Observable[] { r.statusProperty(), r.reviewNotesProperty() });
    private final ObservableList<DailyActivity> trend = FXCollections.observableArrayList();
    private final ObservableList<UserAccount> userView = FXCollections.unmodifiableObservableList(users);
    private final ObservableList<Conversation> groupView = FXCollections.unmodifiableObservableList(groups);
    private final ObservableList<SpamReport> reportView = FXCollections.unmodifiableObservableList(reports);
    private final ObservableList<DailyActivity> trendView = FXCollections.unmodifiableObservableList(trend);
    private final Map<Long, UserAccount> usersById = new ConcurrentHashMap<>();
    private final Map<Long, Conversation> groupsById = new ConcurrentHashMap<>();
    private final Map<Long, SpamReport> reportsById = new ConcurrentHashMap<>();
    private final Map<Long, Message> messages = new ConcurrentHashMap<>();
    private final Map<Long, List<ConversationMember>> members = new ConcurrentHashMap<>();
    private final Map<Long, List<Long>> friends = new ConcurrentHashMap<>();
    private final Map<Long, List<LoginEvent>> logins = new ConcurrentHashMap<>();
    private final Map<Long, List<ActivityEvent>> userActivity = new ConcurrentHashMap<>();
    private final Map<Long, List<ActivityEvent>> groupActivity = new ConcurrentHashMap<>();
    private volatile List<LoginEvent> allLogins = List.of();
    private final ReadOnlyObjectWrapper<DashboardMetrics> metrics =
            new ReadOnlyObjectWrapper<>(new DashboardMetrics(0, 0, 0, 0, 0, 0, 0, 0));
    private volatile Instant from;
    private volatile Instant until;
    private final java.util.concurrent.atomic.AtomicLong dashboardRevision = new java.util.concurrent.atomic.AtomicLong();

    public RemoteAdminService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish) {
        super(client, token, publish);
    }

    @Override public ObservableList<UserAccount> getUsers() { return userView; }
    @Override public ObservableList<Conversation> getGroups() { return groupView; }
    @Override public ObservableList<SpamReport> getReports() { return reportView; }
    @Override public Optional<UserAccount> getUser(long id) { return Optional.ofNullable(usersById.get(id)); }
    @Override public Optional<Conversation> getGroup(long id) { return Optional.ofNullable(groupsById.get(id)); }
    @Override public Optional<SpamReport> getReport(long id) { return Optional.ofNullable(reportsById.get(id)); }
    @Override public Optional<Message> getMessage(long id) { return Optional.ofNullable(messages.get(id)); }
    @Override public List<ConversationMember> getGroupMembers(long id) { return members.getOrDefault(id, List.of()); }
    @Override public List<LoginEvent> getLoginHistory(long id) { return logins.getOrDefault(id, List.of()); }
    @Override public List<LoginEvent> getAllLoginHistory() { return allLogins; }
    @Override public List<Long> getFriendIds(long id) { return friends.getOrDefault(id, List.of()); }
    @Override public List<ActivityEvent> getUserActivity(long id) { return userActivity.getOrDefault(id, List.of()); }
    @Override public List<ActivityEvent> getGroupActivity(long id) { return groupActivity.getOrDefault(id, List.of()); }
    @Override public DashboardMetrics getMetrics() { return metrics.get(); }
    @Override public ReadOnlyObjectProperty<DashboardMetrics> metricsProperty() { return metrics.getReadOnlyProperty(); }
    @Override public ObservableList<DailyActivity> getActivityTrend() { return trendView; }

    private UserAccount rememberUser(UserAccount incoming) {
        UserAccount known = usersById.putIfAbsent(incoming.getId(), incoming);
        if (known == null) { users.add(incoming); return incoming; }
        RemoteData.updateUser(known, incoming);
        return known;
    }

    private Conversation rememberGroup(Conversation incoming) {
        Conversation known = groupsById.putIfAbsent(incoming.getId(), incoming);
        if (known == null) { groups.add(incoming); return incoming; }
        known.updateDetails(incoming.getName(), incoming.getDescription());
        return known;
    }

    private SpamReport rememberReport(SpamReport incoming) {
        SpamReport known = reportsById.putIfAbsent(incoming.getId(), incoming);
        if (known == null) { reports.add(incoming); return incoming; }
        known.synchronize(incoming.getStatus(), incoming.getReviewNotes(), incoming.getAction(), incoming.getReportedUsername());
        return known;
    }

    private List<Map<?, ?>> items(Scope scope, String type, Map<String, Object> payload, String key) throws IOException {
        List<Map<?, ?>> values = new ArrayList<>();
        for (Object value : list(request(scope, type, payload), key)) values.add(object(value));
        return values;
    }

    private IllegalStateException readFailure(IOException error) { return new IllegalStateException(error.getMessage(), error); }

    @Override public List<UserAccount> searchUsers(String query, UserStatus status, UserSort sort, int page, int size) {
        try {
            Scope scope = sessionScope();
            Map<String, Object> payload = new HashMap<>();
            payload.put("query", query); payload.put("status", status == null ? null : status.name());
            payload.put("sort", sort.name()); payload.put("page", page); payload.put("pageSize", size);
            List<UserAccount> found = items(scope, "ADMIN_USERS", payload, "users").stream().map(RemoteAuthService::mapUser).toList();
            AtomicReference<List<UserAccount>> saved = new AtomicReference<>(found);
            apply(scope, () -> saved.set(found.stream().map(this::rememberUser).toList()));
            return saved.get();
        } catch (IOException e) { throw readFailure(e); }
    }

    @Override public List<Conversation> searchGroups(String query, GroupSort sort, int page, int size) {
        try {
            Scope scope = sessionScope();
            List<Conversation> found = items(scope, "ADMIN_GROUPS",
                    Map.of("query", query, "sort", sort.name(), "page", page, "pageSize", size), "groups")
                    .stream().map(RemoteData::conversation).toList();
            Map<Long, List<ConversationMember>> nextMembers = new HashMap<>();
            List<UserAccount> owners = new ArrayList<>();
            for (Conversation group : found) {
                if (!usersById.containsKey(group.getCreatedBy())) {
                    owners.add(RemoteAuthService.mapUser(object(request(scope, "ADMIN_USER_GET", Map.of("userId", group.getCreatedBy())).get("user"))));
                }
                nextMembers.put(group.getId(), items(scope, "ADMIN_GROUP_MEMBERS", Map.of("groupId", group.getId()), "members")
                        .stream().map(RemoteData::member).toList());
            }
            AtomicReference<List<Conversation>> saved = new AtomicReference<>(found);
            apply(scope, () -> { owners.forEach(this::rememberUser); members.putAll(nextMembers); saved.set(found.stream().map(this::rememberGroup).toList()); });
            return saved.get();
        } catch (IOException e) { throw readFailure(e); }
    }

    @Override public List<SpamReport> searchReports(String query, ReportStatus status, ReportSort sort, int page, int size) {
        return searchReports(new ReportFilter(query, null, status == null ? null : status.name(), null, null, sort.name(), null, page, size));
    }

    @Override public List<SpamReport> searchReportsForConversation(long id, String query, ReportStatus status, ReportSort sort, int page, int size) {
        return searchReports(new ReportFilter(query, null, status == null ? null : status.name(), null, null, sort.name(), id, page, size));
    }

    @Override public List<SpamReport> searchReports(ReportFilter filter) {
        try {
            Scope scope = sessionScope();
            List<SpamReport> found = items(scope, "ADMIN_REPORTS", RemoteData.reportFilter(filter), "reports").stream().map(RemoteData::report).toList();
            AtomicReference<List<SpamReport>> saved = new AtomicReference<>(found);
            apply(scope, () -> saved.set(found.stream().map(this::rememberReport).toList()));
            return saved.get();
        } catch (IOException e) { throw readFailure(e); }
    }

    @Override public void loadUser(long id) throws IOException {
        Scope scope = sessionScope();
        UserAccount user = RemoteAuthService.mapUser(object(request(scope, "ADMIN_USER_GET", Map.of("userId", id)).get("user")));
        List<UserAccount> contacts = items(scope, "ADMIN_FRIENDS", Map.of("userId", id), "users").stream().map(RemoteAuthService::mapUser).toList();
        List<LoginEvent> history = items(scope, "ADMIN_LOGINS", Map.of("userId", id), "logins").stream().map(RemoteData::login).toList();
        List<ActivityEvent> events = items(scope, "ADMIN_USER_ACTIVITY_EVENTS", Map.of("userId", id), "events").stream().map(RemoteData::activity).toList();
        apply(scope, () -> {
            rememberUser(user); contacts.forEach(this::rememberUser);
            friends.put(id, contacts.stream().map(UserAccount::getId).toList());
            logins.put(id, history); userActivity.put(id, events);
        });
    }

    @Override public void loadGroup(long id) throws IOException {
        Scope scope = sessionScope();
        Conversation group = RemoteData.conversation(object(request(scope, "ADMIN_GROUP_GET", Map.of("groupId", id)).get("group")));
        List<ConversationMember> next = items(scope, "ADMIN_GROUP_MEMBERS", Map.of("groupId", id), "members").stream().map(RemoteData::member).toList();
        List<UserAccount> accounts = new ArrayList<>();
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(group.getCreatedBy());
        next.forEach(member -> ids.add(member.getUserId()));
        for (long userId : ids) accounts.add(RemoteAuthService.mapUser(object(request(scope, "ADMIN_USER_GET", Map.of("userId", userId)).get("user"))));
        List<ActivityEvent> events = items(scope, "ADMIN_GROUP_ACTIVITY_EVENTS", Map.of("groupId", id), "events").stream().map(RemoteData::activity).toList();
        apply(scope, () -> { rememberGroup(group); accounts.forEach(this::rememberUser); members.put(id, next); groupActivity.put(id, events); });
    }

    @Override public void loadReport(long id) throws IOException {
        Scope scope = sessionScope();
        Map<String, Object> data = request(scope, "ADMIN_REPORT_GET", Map.of("reportId", id));
        SpamReport report = RemoteData.report(object(data.get("report")));
        Message message = RemoteData.message(object(data.get("message")));
        List<UserAccount> accounts = new ArrayList<>();
        for (long userId : new long[] { report.getReporterId(), report.getReportedUserId() }) {
            accounts.add(RemoteAuthService.mapUser(object(request(scope, "ADMIN_USER_GET", Map.of("userId", userId)).get("user"))));
        }
        apply(scope, () -> { rememberReport(report); accounts.forEach(this::rememberUser); messages.put(message.getId(), message); });
    }

    @Override public void loadLogins() throws IOException {
        Scope scope = sessionScope();
        List<LoginEvent> next = items(scope, "ADMIN_LOGINS", Map.of(), "logins").stream().map(RemoteData::login).toList();
        List<UserAccount> accounts = new ArrayList<>();
        for (long userId : next.stream().map(LoginEvent::userId).distinct().toList()) {
            accounts.add(RemoteAuthService.mapUser(object(request(scope, "ADMIN_USER_GET", Map.of("userId", userId)).get("user"))));
        }
        apply(scope, () -> { accounts.forEach(this::rememberUser); allLogins = next; });
    }

    @Override public void refresh() throws IOException {
        try {
            Scope scope = sessionScope();
            for (int page = 0; ; page++) {
                List<UserAccount> next = searchUsers("", null, UserSort.NAME, page, 200);
                if (next.size() < 200) break;
            }
            for (int page = 0; ; page++) {
                List<Conversation> next = searchGroups("", GroupSort.NAME, page, 200);
                if (next.size() < 200) break;
            }
            for (int page = 0; ; page++) {
                List<SpamReport> next = searchReports("", null, ReportSort.NEWEST, page, 200);
                if (next.size() < 200) break;
            }
            loadLogins();
            refreshDashboard(scope);
        } catch (IllegalStateException error) {
            if (error.getCause() instanceof IOException io) throw io;
            throw error;
        }
    }

    private Map<String, Object> profile(String name, String username, String email, String address, LocalDate birth, String gender) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("fullName", name); payload.put("username", username); payload.put("email", email);
        payload.put("address", address); payload.put("dateOfBirth", birth == null ? null : birth.toString()); payload.put("gender", gender);
        return payload;
    }

    @Override public ValidationResult<UserAccount> createUser(String name, String username, String email, String address, LocalDate birth, String gender) {
        return ValidationResult.failure(List.of(ValidationError.global("Enter an initial password.")));
    }

    @Override public ValidationResult<UserAccount> createUser(String name, String username, String email, String address, LocalDate birth, String gender, String password) {
        Map<String, Object> payload = profile(name, username, email, address, birth, gender);
        payload.put("initialPassword", password);
        return saveUser("ADMIN_USER_CREATE", payload);
    }

    @Override public ValidationResult<UserAccount> updateUser(long id, String name, String username, String email, String address, LocalDate birth, String gender) {
        Map<String, Object> payload = profile(name, username, email, address, birth, gender);
        payload.put("userId", id);
        return saveUser("ADMIN_USER_UPDATE", payload);
    }

    private ValidationResult<UserAccount> saveUser(String type, Map<String, Object> payload) {
        try {
            Scope scope = sessionScope();
            UserAccount incoming = RemoteAuthService.mapUser(object(request(scope, type, payload).get("user")));
            AtomicReference<UserAccount> result = new AtomicReference<>(incoming);
            apply(scope, () -> result.set(rememberUser(incoming)));
            refreshAfterWrite(scope);
            return ValidationResult.success(result.get());
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    private ValidationResult<Void> changeAccount(String type, long id, Map<String, Object> payload, UserStatus status) {
        try {
            Scope scope = sessionScope();
            request(scope, type, payload);
            apply(scope, () -> {
                if (status != null && usersById.containsKey(id)) { usersById.get(id).setStatus(status); usersById.get(id).setOnline(false); }
            });
            refreshAfterWrite(scope);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    @Override public ValidationResult<Void> deleteUser(long id) { return changeAccount("ADMIN_USER_DELETE", id, Map.of("userId", id), UserStatus.DELETED); }
    @Override public ValidationResult<Void> setUserPassword(long id, String password) { return changeAccount("ADMIN_USER_PASSWORD", id, Map.of("userId", id, "password", password), null); }
    @Override public ValidationResult<Void> lockUser(long id, String reason) {
        if (reason == null || reason.isBlank()) return ValidationResult.failure(List.of(ValidationError.global("Enter a moderation decision before restricting this account.")));
        return changeAccount("ADMIN_USER_LOCK", id, Map.of("userId", id, "locked", true, "reason", reason.strip()), UserStatus.LOCKED);
    }
    @Override public ValidationResult<Void> unlockUser(long id) { return changeAccount("ADMIN_USER_LOCK", id, Map.of("userId", id, "locked", false), UserStatus.ACTIVE); }

    private ValidationResult<Void> moderate(long id, String action, String notes) {
        try {
            Scope scope = sessionScope();
            SpamReport report = RemoteData.report(object(request(scope, "ADMIN_REPORT_MODERATE",
                    Map.of("reportId", id, "action", action, "notes", notes)).get("report")));
            apply(scope, () -> {
                rememberReport(report);
                if ("SUSPEND".equals(action) && usersById.containsKey(report.getReportedUserId())) {
                    usersById.get(report.getReportedUserId()).setStatus(UserStatus.LOCKED);
                }
            });
            refreshAfterWrite(scope);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    @Override public ValidationResult<Void> reviewReport(long id, String notes) { return moderate(id, "REVIEW", notes); }
    @Override public ValidationResult<Void> dismissReport(long id, String notes) { return moderate(id, "DISMISS", notes); }
    @Override public ValidationResult<Void> warnUser(long id, String notes) { return moderate(id, "WARN", notes); }
    @Override public ValidationResult<Void> suspendUser(long id, String notes) { return moderate(id, "SUSPEND", notes); }

    @Override public List<UserAccount> findRegistrations(StatsFilter filter) {
        try {
            Scope scope = sessionScope();
            List<UserAccount> found = items(scope, "ADMIN_REGISTRATIONS", RemoteData.statsFilter(filter), "users").stream().map(RemoteAuthService::mapUser).toList();
            apply(scope, () -> found.forEach(this::rememberUser));
            return found;
        } catch (IOException error) { throw readFailure(error); }
    }

    @Override public List<FriendRow> findFriendCounts(StatsFilter filter) {
        try {
            Scope scope = sessionScope();
            List<FriendRow> rows = new ArrayList<>();
            for (Map<?, ?> data : items(scope, "ADMIN_FRIEND_COUNTS", RemoteData.statsFilter(filter), "rows")) {
                rows.add(new FriendRow(RemoteAuthService.mapUser(object(data.get("user"))), RemoteData.number(data, "direct"), RemoteData.number(data, "extended")));
            }
            apply(scope, () -> rows.forEach(row -> rememberUser(row.user())));
            return rows;
        } catch (IOException error) { throw readFailure(error); }
    }

    @Override public List<ActivityRow> findActivity(StatsFilter filter) {
        try {
            Scope scope = sessionScope();
            List<ActivityRow> rows = new ArrayList<>();
            for (Map<?, ?> data : items(scope, "ADMIN_ACTIVITY", RemoteData.statsFilter(filter), "rows")) {
                rows.add(new ActivityRow(RemoteAuthService.mapUser(object(data.get("user"))),
                        RemoteData.number(data, "opens"), RemoteData.number(data, "people"), RemoteData.number(data, "groups")));
            }
            apply(scope, () -> rows.forEach(row -> rememberUser(row.user())));
            return rows;
        } catch (IOException error) { throw readFailure(error); }
    }

    @Override public List<MonthRow> findMonths(int year) {
        try {
            List<MonthRow> rows = new ArrayList<>();
            for (Map<?, ?> data : items(sessionScope(), "ADMIN_MONTHS", Map.of("year", year), "months")) {
                rows.add(new MonthRow(Math.toIntExact(RemoteData.number(data, "month")), RemoteData.number(data, "registrations"), RemoteData.number(data, "openingUsers")));
            }
            if (rows.size() != 12) throw new IOException("Expected twelve months");
            return rows;
        } catch (IOException error) { throw readFailure(error); }
    }

    private void refreshDashboard(Scope scope) throws IOException {
        refreshDashboard(scope, from, until);
    }

    private void refreshDashboard(Scope scope, Instant start, Instant end) throws IOException {
        long revision = dashboardRevision.incrementAndGet();
        Map<String, Object> payload = new HashMap<>();
        payload.put("from", RemoteData.time(start)); payload.put("until", RemoteData.time(end));
        Map<String, Object> data = request(scope, "ADMIN_DASHBOARD", payload);
        DashboardMetrics next = RemoteData.metrics(object(data.get("metrics")));
        List<DailyActivity> days = new ArrayList<>();
        for (Object value : list(data, "trend")) days.add(RemoteData.daily(object(value)));
        apply(scope, () -> {
            if (dashboardRevision.get() != revision) return;
            from = start; until = end; metrics.set(next); trend.setAll(days);
        });
    }

    @Override public ValidationResult<Void> setDateRange(Instant start, Instant end) {
        if (start == null || end == null || !start.isBefore(end)) return ValidationResult.failure(List.of(ValidationError.global("Choose a start before the end.")));
        try { Scope scope = sessionScope(); refreshDashboard(scope, start, end); return ValidationResult.success(null); }
        catch (IOException | RuntimeException error) { return failure(error); }
    }

    private void refreshAfterWrite(Scope scope) {
        try { refreshDashboard(scope); }
        catch (IOException | RuntimeException ignored) { /* The write was confirmed. The next dashboard load refreshes its counts. */ }
    }

    public void clear() {
        reset(() -> {
            users.clear(); groups.clear(); reports.clear(); trend.clear();
            usersById.clear(); groupsById.clear(); reportsById.clear(); messages.clear(); members.clear(); friends.clear();
            logins.clear(); userActivity.clear(); groupActivity.clear(); allLogins = List.of(); from = null; until = null;
            metrics.set(new DashboardMetrics(0, 0, 0, 0, 0, 0, 0, 0));
        });
    }
}
