package com.chatsystem.shared.mock.service;

import com.chatsystem.shared.mock.MockDataStore;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.*;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.validation.*;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import java.time.*;
import java.util.*;

public final class InMemoryAdminService implements AdminService, AutoCloseable {

    private final InvalidationListener refreshListener = ignored -> refresh();
    private final MockDataStore store;
    private final ObservableList<Conversation> groups = FXCollections.observableArrayList();
    private final ObservableList<Conversation> groupsView = FXCollections.unmodifiableObservableList(groups);
    private final ObservableList<DailyActivity> trend = FXCollections.observableArrayList();
    private final ObservableList<DailyActivity> trendView = FXCollections.unmodifiableObservableList(trend);
    private final ReadOnlyObjectWrapper<DashboardMetrics> metrics = new ReadOnlyObjectWrapper<>(this, "metrics");
    private Instant from = Instant.MIN;
    private Instant until = Instant.MAX;

    public InMemoryAdminService(MockDataStore store) {
        this.store = Objects.requireNonNull(store);
        InvalidationListener refresh = refreshListener;
        store.getUsers().addListener(refresh);
        store.getConversations().addListener(refresh);
        store.getMembers().addListener(refresh);
        store.getMessages().addListener(refresh);
        store.getReports().addListener(refresh);
        store.getLoginEvents().addListener(refresh);
        store.getActivityEvents().addListener(refresh);
        refresh();
    }

    @Override
    public ObservableList<UserAccount> getUsers() {
        return store.getUsers();
    }

    @Override
    public ObservableList<Conversation> getGroups() {
        return groupsView;
    }

    @Override
    public ObservableList<SpamReport> getReports() {
        return store.getReports();
    }

    @Override
    public Optional<UserAccount> getUser(long userId) {
        return store.getUsers().stream().filter(u -> u.getId() == userId).findFirst();
    }

    @Override
    public Optional<Conversation> getGroup(long groupId) {
        return store.getConversations().stream().filter(c -> c.getId() == groupId && c.getType() == ConversationType.GROUP).findFirst();
    }

    @Override
    public Optional<SpamReport> getReport(long reportId) {
        return store.getReports().stream().filter(r -> r.getId() == reportId).findFirst();
    }

    @Override
    public Optional<Message> getMessage(long messageId) {
        return store.getMessages().stream().filter(m -> m.getId() == messageId).findFirst();
    }

    @Override
    public List<UserAccount> searchUsers(String query, UserStatus status, UserSort sort, int page, int pageSize) {
        String text = MockServiceQueries.normalize(query);
        Comparator<UserAccount> order = switch (Objects.requireNonNull(sort)) {
            case NAME ->
                Comparator.comparing(u -> MockServiceQueries.normalize(u.getDisplayName()));
            case NEWEST ->
                Comparator.comparing(UserAccount::getCreatedAt).reversed();
            case RECENT_LOGIN ->
                Comparator.comparing((UserAccount u) -> lastLogin(u.getId())).reversed();
        };
        return MockServiceQueries.page(store.getUsers().stream().filter(u -> status == null || u.getStatus() == status)
                .filter(u -> MockServiceQueries.normalize(u.getDisplayName()).contains(text)
                        || MockServiceQueries.normalize(u.getUsername()).contains(text)
                        || MockServiceQueries.normalize(u.getEmail()).contains(text)
                        || Long.toString(u.getId()).equals(text))
                .sorted(order.thenComparingLong(UserAccount::getId)).toList(), page, pageSize);
    }

    @Override
    public List<Conversation> searchGroups(String query, GroupSort sort, int page, int pageSize) {
        String text = MockServiceQueries.normalize(query);
        Comparator<Conversation> order = switch (Objects.requireNonNull(sort)) {
            case NAME ->
                Comparator.comparing(c -> MockServiceQueries.normalize(c.getName()));
            case NEWEST ->
                Comparator.comparing(Conversation::getCreatedAt).reversed();
            case MEMBER_COUNT ->
                Comparator.comparingLong((Conversation c) -> getGroupMembers(c.getId()).size()).reversed();
        };
        return MockServiceQueries.page(groups.stream().filter(c -> MockServiceQueries.normalize(c.getName()).contains(text)
                || MockServiceQueries.normalize(c.getDescription()).contains(text)
                || getUser(c.getCreatedBy()).map(owner -> MockServiceQueries.normalize(owner.getDisplayName()).contains(text)
                        || MockServiceQueries.normalize(owner.getUsername()).contains(text)).orElse(false))
                .sorted(order.thenComparingLong(Conversation::getId)).toList(), page, pageSize);
    }

    @Override
    public List<SpamReport> searchReports(String query, ReportStatus status, ReportService.ReportSort sort, int page, int pageSize) {
        return MockServiceQueries.reports(store.getReports(), store.getUsers(), query, status, sort, page, pageSize);
    }

    @Override
    public List<SpamReport> searchReportsForConversation(long conversationId, String query, ReportStatus status,
            ReportService.ReportSort sort, int page, int pageSize) {
        if (getGroup(conversationId).isEmpty()) {
            return List.of();
        }
        List<Long> messageIds = store.getMessages().stream().filter(m -> m.getConversationId() == conversationId)
                .map(Message::getId).toList();
        List<SpamReport> scoped = store.getReports().stream().filter(r -> messageIds.contains(r.getMessageId())).toList();
        return MockServiceQueries.reports(scoped, store.getUsers(), query, status, sort, page, pageSize);
    }

    @Override
    public List<ConversationMember> getGroupMembers(long groupId) {
        if (getGroup(groupId).isEmpty()) {
            return List.of();
        }
        return store.getMembers().stream().filter(m -> m.getConversationId() == groupId && m.getLeftAt() == null)
                .sorted(Comparator.comparingLong(ConversationMember::getUserId)).toList();
    }

    @Override
    public List<LoginEvent> getAllLoginHistory() {
        return store.getLoginEvents().stream()
                .sorted(Comparator.comparing(LoginEvent::loggedInAt).reversed().thenComparingLong(LoginEvent::id))
                .toList();
    }

    @Override
    public List<Long> getFriendIds(long userId) {
        if (getUser(userId).isEmpty()) {
            return List.of();
        }
        return store.getFriendships().stream().filter(f -> f.firstUserId() == userId || f.secondUserId() == userId)
                .map(f -> f.firstUserId() == userId ? f.secondUserId() : f.firstUserId())
                .sorted().toList();
    }

    @Override
    public List<LoginEvent> getLoginHistory(long userId) {
        if (getUser(userId).isEmpty()) {
            return List.of();
        }
        return store.getLoginEvents().stream().filter(e -> e.userId() == userId)
                .sorted(Comparator.comparing(LoginEvent::loggedInAt).thenComparingLong(LoginEvent::id).reversed()).toList();
    }

    @Override
    public List<ActivityEvent> getUserActivity(long userId) {
        if (getUser(userId).isEmpty()) {
            return List.of();
        }
        return store.getActivityEvents().stream().filter(e -> e.userId() == userId).sorted(activityOrder()).toList();
    }

    @Override
    public List<ActivityEvent> getGroupActivity(long groupId) {
        if (getGroup(groupId).isEmpty()) {
            return List.of();
        }
        return store.getActivityEvents().stream().filter(e -> Long.valueOf(groupId).equals(e.conversationId()))
                .sorted(activityOrder()).toList();
    }

    private List<ValidationError> userErrors(long id, String name, String username, String email) {
        List<ValidationError> errors = new ArrayList<>();
        if (name == null || name.isBlank()) {
            errors.add(ValidationError.field("name", "Full name is required"));
        }
        if (username == null || !username.matches("[A-Za-z0-9_]{3,32}")) {
            errors.add(ValidationError.field("username", "Username must have 3-32 letters, numbers or underscores")); 
        }else if (store.isMockUsernameTaken(username, id)) {
            errors.add(ValidationError.field("username", "Username already exists"));
        }
        if (email == null || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            errors.add(ValidationError.field("email", "Enter a valid email")); 
        }else if (store.getUsers().stream().anyMatch(u -> u.getId() != id && u.getEmail().equalsIgnoreCase(email))) {
            errors.add(ValidationError.field("email", "Email already exists"));
        }
        return errors;
    }

    @Override
    public ValidationResult<UserAccount> createUser(String name, String username, String email,
            String address, LocalDate birthDate, String gender) {
        var errors = userErrors(-1, name, username, email);
        if (!errors.isEmpty()) {
            return ValidationResult.failure(errors);
        }
        // Mock-only credential, not real account provisioning or email delivery.
        UserAccount user = store.createMockAccount(name.strip(), email.strip(), "DemoPass123!");
        user.updateProfile(name.strip(), username.strip(), "");
        user.updatePersonalDetails(address, birthDate, gender);
        return ValidationResult.success(user);
    }

    @Override
    public ValidationResult<UserAccount> updateUser(long id, String name, String username, String email,
            String address, LocalDate birthDate, String gender) {
        UserAccount u = getUser(id).filter(x -> x.getStatus() != UserStatus.DELETED).orElse(null);
        if (u == null) {
            return failure("User is not available");
        }
        var errors = userErrors(id, name, username, email);
        if (!errors.isEmpty()) {
            return ValidationResult.failure(errors);
        }
        u.updateProfile(name.strip(), username.strip(), u.getBio());
        u.updateEmail(email.strip());
        u.updatePersonalDetails(address, birthDate, gender);
        return ValidationResult.success(u);
    }

    @Override
    public ValidationResult<Void> deleteUser(long id) {
        UserAccount u = getUser(id).filter(x -> x.getStatus() != UserStatus.DELETED).orElse(null);
        if (u == null) {
            return failure("User is not available");
        }
        u.setStatus(UserStatus.DELETED);
        u.setOnline(false);
        return ValidationResult.success(null);
    }

    @Override
    public ValidationResult<Void> setUserPassword(long id, String password) {
        if (getUser(id).filter(u -> u.getStatus() != UserStatus.DELETED).isEmpty()) {
            return failure("User is not available");
        }
        if (password == null || password.length() < 8) {
            return failure("Use at least eight characters");
        }
        store.replaceMockPassword(id, password);
        return ValidationResult.success(null);
    }

    @Override
    public ValidationResult<Void> lockUser(long userId, String reason) {
        if (!validNotes(reason)) return failure("Enter a moderation decision before restricting this account.");
        return changeStatus(userId, UserStatus.ACTIVE, UserStatus.LOCKED);
    }

    @Override
    public ValidationResult<Void> unlockUser(long userId) {
        return changeStatus(userId, UserStatus.LOCKED, UserStatus.ACTIVE);
    }

    private ValidationResult<Void> changeStatus(long userId, UserStatus expected, UserStatus next) {
        UserAccount user = getUser(userId).orElse(null);
        if (user == null || user.getStatus() != expected) {
            return failure("This account is no longer available for that status change");
        }
        user.setStatus(next);
        return ValidationResult.success(null);
    }

    @Override
    public ValidationResult<Void> reviewReport(long reportId, String notes) {
        return resolve(reportId, notes, ReportStatus.REVIEWED, "");
    }

    @Override
    public ValidationResult<Void> dismissReport(long reportId, String notes) {
        return resolve(reportId, notes, ReportStatus.DISMISSED, "");
    }

    @Override
    public ValidationResult<Void> warnUser(long reportId, String notes) {
        return resolve(reportId, notes, ReportStatus.REVIEWED, "Warning: ");
    }

    @Override
    public ValidationResult<Void> suspendUser(long reportId, String notes) {
        SpamReport report = pendingReport(reportId);
        if (report == null || !validNotes(notes)) {
            return failure("Choose a pending report and enter review notes");
        }
        UserAccount target = getUser(report.getReportedUserId()).orElse(null);
        if (target == null || target.getStatus() == UserStatus.DELETED) {
            return failure("The reported account is unavailable");
        }
        target.setStatus(UserStatus.LOCKED);
        report.review(ReportStatus.REVIEWED, "Suspension: " + notes.strip());
        report.synchronize(ReportStatus.REVIEWED, report.getReviewNotes(), "SUSPEND", target.getUsername());
        return ValidationResult.success(null);
    }

    private ValidationResult<Void> resolve(long reportId, String notes, ReportStatus status, String decision) {
        SpamReport report = pendingReport(reportId);
        if (report == null || !validNotes(notes)) {
            return failure("Choose a pending report and enter review notes");
        }
        report.review(status, decision + notes.strip());
        String action = status == ReportStatus.DISMISSED ? "DISMISS" : decision.isEmpty() ? "REVIEW" : "WARN";
        report.synchronize(status, report.getReviewNotes(), action, getUser(report.getReportedUserId()).map(UserAccount::getUsername).orElse(""));
        return ValidationResult.success(null);
    }

    private SpamReport pendingReport(long reportId) {
        return getReport(reportId).filter(r -> r.getStatus() == ReportStatus.PENDING).orElse(null);
    }

    private static boolean validNotes(String notes) {
        return notes != null && !notes.isBlank();
    }

    @Override
    public DashboardMetrics getMetrics() {
        return metrics.get();
    }

    @Override
    public ReadOnlyObjectProperty<DashboardMetrics> metricsProperty() {
        return metrics.getReadOnlyProperty();
    }

    @Override
    public ObservableList<DailyActivity> getActivityTrend() {
        return trendView;
    }

    @Override
    public ValidationResult<Void> setDateRange(Instant fromInclusive, Instant toExclusive) {
        if (fromInclusive == null || toExclusive == null || !fromInclusive.isBefore(toExclusive)) {
            return failure("Choose a start before the end of the date range");
        }
        from = fromInclusive;
        until = toExclusive;
        refresh();
        return ValidationResult.success(null);
    }

    @Override public void refresh() {
        groups.setAll(store.getConversations().stream().filter(c -> c.getType() == ConversationType.GROUP)
                .sorted(Comparator.comparingLong(Conversation::getId)).toList());
        metrics.set(new DashboardMetrics(store.getUsers().size(),
                store.getUsers().stream().filter(u -> u.getStatus() == UserStatus.ACTIVE).count(),
                store.getUsers().stream().filter(u -> u.getStatus() == UserStatus.LOCKED).count(), groups.size(),
                store.getReports().stream().filter(r -> r.getStatus() == ReportStatus.PENDING).count(),
                store.getMessages().stream().filter(m -> inRange(m.getSentAt())).count(),
                store.getLoginEvents().stream().filter(e -> inRange(e.loggedInAt())).count(),
                store.getActivityEvents().stream().filter(e -> inRange(e.occurredAt())).map(ActivityEvent::userId).distinct().count()));
        Map<LocalDate, long[]> days = new TreeMap<>();
        store.getActivityEvents().stream().filter(e -> inRange(e.occurredAt())).forEach(e -> {
            long[] counts = days.computeIfAbsent(e.occurredAt().atZone(ZoneOffset.UTC).toLocalDate(), ignored -> new long[2]);
            counts[e.type() == ActivityType.APP_OPEN ? 0 : 1]++;
        });
        trend.setAll(days.entrySet().stream().map(e -> new DailyActivity(e.getKey(), e.getValue()[0], e.getValue()[1])).toList());
    }

    private boolean inRange(Instant time) {
        return !time.isBefore(from) && time.isBefore(until);
    }

    private Instant lastLogin(long userId) {
        return store.getLoginEvents().stream().filter(e -> e.userId() == userId).map(LoginEvent::loggedInAt)
                .max(Comparator.naturalOrder()).orElse(Instant.MIN);
    }

    private static Comparator<ActivityEvent> activityOrder() {
        return Comparator.comparing(ActivityEvent::occurredAt).thenComparingLong(ActivityEvent::id).reversed();
    }

    @Override public ValidationResult<UserAccount> createUser(String name, String username, String email,
            String address, LocalDate birthDate, String gender, String initialPassword) {
        if (initialPassword == null || initialPassword.length() < 8
                || initialPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || !initialPassword.matches(".*[A-Z].*") || !initialPassword.matches(".*[a-z].*")
                || !initialPassword.matches(".*[0-9].*")
                || initialPassword.chars().noneMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))) {
            return failure("Use uppercase, lowercase, a digit and a special character, with 8–72 UTF-8 bytes.");
        }
        var result = createUser(name, username, email, address, birthDate, gender);
        result.value().ifPresent(user -> store.replaceMockPassword(user.getId(), initialPassword));
        return result;
    }

    @Override public List<SpamReport> searchReports(ReportFilter filter) {
        List<SpamReport> scoped = store.getReports().stream()
                .filter(report -> range(report.getCreatedAt(), filter.from(), filter.until()))
                .filter(report -> getUser(report.getReportedUserId()).map(user -> MockServiceQueries.normalize(user.getUsername())
                        .contains(MockServiceQueries.normalize(filter.reportedUsername()))).orElse(false))
                .filter(report -> filter.conversationId() == null || getMessage(report.getMessageId())
                        .map(message -> filter.conversationId() == message.getConversationId()).orElse(false)).toList();
        return MockServiceQueries.reports(scoped, store.getUsers(), filter.query(),
                filter.status() == null ? null : ReportStatus.valueOf(filter.status()),
                ReportService.ReportSort.valueOf(Objects.requireNonNullElse(filter.sort(), "NEWEST")), filter.page(), filter.pageSize());
    }

    private List<UserAccount> statisticalUsers(StatsFilter filter) {
        Comparator<UserAccount> order = switch (Objects.requireNonNullElse(filter.sort(), "NAME")) {
            case "NAME" -> Comparator.comparing(user -> MockServiceQueries.normalize(user.getDisplayName()));
            case "NEWEST" -> Comparator.comparing(UserAccount::getCreatedAt).reversed();
            case "OLDEST" -> Comparator.comparing(UserAccount::getCreatedAt);
            default -> throw new IllegalArgumentException("Unsupported statistics sort.");
        };
        return store.getUsers().stream().filter(user -> MockServiceQueries.normalize(user.getDisplayName())
                .contains(MockServiceQueries.normalize(filter.query()))).sorted(order.thenComparingLong(UserAccount::getId)).toList();
    }

    @Override public List<UserAccount> findRegistrations(StatsFilter filter) {
        return statisticalUsers(filter).stream().filter(user -> range(user.getCreatedAt(), filter.from(), filter.until())).toList();
    }

    @Override public List<FriendRow> findFriendCounts(StatsFilter filter) {
        List<FriendRow> rows = new ArrayList<>();
        for (UserAccount user : statisticalUsers(filter)) {
            List<Long> direct = getFriendIds(user.getId());
            Set<Long> extended = new HashSet<>(direct);
            for (long friend : direct) extended.addAll(getFriendIds(friend));
            extended.remove(user.getId());
            if (threshold(direct.size(), filter)) rows.add(new FriendRow(user, direct.size(), extended.size()));
        }
        return rows;
    }

    @Override public List<ActivityRow> findActivity(StatsFilter filter) {
        List<ActivityRow> rows = new ArrayList<>();
        for (UserAccount user : statisticalUsers(filter)) {
            long opens = getUserActivity(user.getId()).stream().filter(event -> event.type() == ActivityType.APP_OPEN
                    && range(event.occurredAt(), filter.from(), filter.until())).count();
            Set<Long> people = new HashSet<>(), groups = new HashSet<>();
            for (Message message : store.getMessages()) {
                if (message.getSenderId() != user.getId() || !range(message.getSentAt(), filter.from(), filter.until())) continue;
                Conversation conversation = store.getConversations().stream().filter(c -> c.getId() == message.getConversationId()).findFirst().orElseThrow();
                if (conversation.getType() == ConversationType.GROUP) groups.add(conversation.getId());
                else store.getMembers().stream().filter(member -> member.getConversationId() == conversation.getId()
                        && member.getUserId() != user.getId()).forEach(member -> people.add(member.getUserId()));
            }
            long value = switch (Objects.requireNonNullElse(filter.metric(), "opens")) {
                case "opens" -> opens; case "people" -> people.size(); case "groups" -> groups.size();
                default -> throw new IllegalArgumentException("Unsupported activity metric.");
            };
            if (opens + people.size() + groups.size() > 0 && threshold(value, filter)) {
                rows.add(new ActivityRow(user, opens, people.size(), groups.size()));
            }
        }
        return rows;
    }

    @Override public List<MonthRow> findMonths(int year) {
        List<MonthRow> rows = new ArrayList<>();
        for (int month = 1; month <= 12; month++) {
            Instant start = LocalDate.of(year, month, 1).atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant end = LocalDate.of(year, month, 1).plusMonths(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            rows.add(new MonthRow(month, store.getUsers().stream().filter(user -> range(user.getCreatedAt(), start, end)).count(),
                    store.getActivityEvents().stream().filter(event -> event.type() == ActivityType.APP_OPEN
                            && range(event.occurredAt(), start, end)).map(ActivityEvent::userId).distinct().count()));
        }
        return rows;
    }

    private boolean range(Instant time, Instant start, Instant end) {
        return (start == null || !time.isBefore(start)) && (end == null || time.isBefore(end));
    }

    private boolean threshold(long value, StatsFilter filter) {
        if (filter.threshold() == null) return true;
        return switch (Objects.requireNonNullElse(filter.operator(), "=")) {
            case "=" -> value == filter.threshold(); case "<" -> value < filter.threshold(); case ">" -> value > filter.threshold();
            default -> throw new IllegalArgumentException("Unsupported comparison.");
        };
    }

    private static <T> ValidationResult<T> failure(String message) {
        return ValidationResult.failure(List.of(ValidationError.global(message)));
    }

    @Override public void close() {
        store.getUsers().removeListener(refreshListener);
        store.getConversations().removeListener(refreshListener);
        store.getMembers().removeListener(refreshListener);
        store.getMessages().removeListener(refreshListener);
        store.getReports().removeListener(refreshListener);
        store.getLoginEvents().removeListener(refreshListener);
        store.getActivityEvents().removeListener(refreshListener);
    }
}
