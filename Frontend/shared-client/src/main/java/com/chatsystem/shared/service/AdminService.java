package com.chatsystem.shared.service;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.*;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.collections.ObservableList;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Pre-authenticated local administrator. Query snapshots use zero-based pages and stable ID ties. */
public interface AdminService {
    enum UserSort { NAME, NEWEST, RECENT_LOGIN }
    enum GroupSort { NAME, NEWEST, MEMBER_COUNT }
    /** Account/group/queue totals are current; message/login/activity counts use the selected date range. */
    record DashboardMetrics(long totalUsers, long activeUsers, long lockedUsers, long totalGroups,
                            long pendingReports, long messageCount, long loginCount, long activeUsersInRange) { }
    record DailyActivity(LocalDate date, long appOpens, long messages) { }
    record FriendRow(UserAccount user, long direct, long extended) { }
    record ActivityRow(UserAccount user, long opens, long people, long groups) { }
    record MonthRow(int month, long registrations, long openingUsers) { }
    record ReportFilter(String query, String reportedUsername, String status, Instant from, Instant until,
                        String sort, Long conversationId, int page, int pageSize) { }
    record StatsFilter(String query, Instant from, Instant until, String sort,
                       String metric, String operator, Long threshold) { }

    ObservableList<UserAccount> getUsers();
    ObservableList<Conversation> getGroups();
    ObservableList<SpamReport> getReports();
    Optional<UserAccount> getUser(long userId);
    Optional<Conversation> getGroup(long groupId);
    Optional<SpamReport> getReport(long reportId);
    Optional<Message> getMessage(long messageId);
    List<UserAccount> searchUsers(String query, UserStatus status, UserSort sort, int page, int pageSize);
    List<Conversation> searchGroups(String query, GroupSort sort, int page, int pageSize);
    List<SpamReport> searchReports(String query, ReportStatus status, ReportService.ReportSort sort, int page, int pageSize);
    /** Moderation queue projection scoped to reports whose message belongs to one conversation. */
    List<SpamReport> searchReportsForConversation(long conversationId, String query, ReportStatus status,
                                                  ReportService.ReportSort sort, int page, int pageSize);
    List<ConversationMember> getGroupMembers(long groupId);
    List<LoginEvent> getLoginHistory(long userId);
    /** System-wide chronological login audit for the V1 administrator interface. */
    List<LoginEvent> getAllLoginHistory();
    /** Direct friend IDs in the mock graph; excludes the subject. */
    List<Long> getFriendIds(long userId);
    List<ActivityEvent> getUserActivity(long userId);
    List<ActivityEvent> getGroupActivity(long groupId);
    default void refresh() throws java.io.IOException { }
    default void loadUser(long userId) throws java.io.IOException { }
    default void loadGroup(long groupId) throws java.io.IOException { }
    default void loadReport(long reportId) throws java.io.IOException { }
    default void loadLogins() throws java.io.IOException { }
    List<SpamReport> searchReports(ReportFilter filter);
    List<UserAccount> findRegistrations(StatsFilter filter);
    List<FriendRow> findFriendCounts(StatsFilter filter);
    List<ActivityRow> findActivity(StatsFilter filter);
    List<MonthRow> findMonths(int year);
    ValidationResult<UserAccount> createUser(String name, String username, String email,
                                            String address, LocalDate birthDate, String gender, String initialPassword);
    /** Delete marks the account DELETED (soft delete). */
    ValidationResult<UserAccount> createUser(String name, String username, String email,
                                            String address, LocalDate birthDate, String gender);
    ValidationResult<UserAccount> updateUser(long userId, String name, String username, String email,
                                            String address, LocalDate birthDate, String gender);
    ValidationResult<Void> deleteUser(long userId);
    ValidationResult<Void> setUserPassword(long userId, String newPassword);
    default ValidationResult<Void> lockUser(long userId) { return lockUser(userId, null); }
    ValidationResult<Void> lockUser(long userId, String reason);
    ValidationResult<Void> unlockUser(long userId);
    ValidationResult<Void> reviewReport(long reportId, String notes);
    ValidationResult<Void> dismissReport(long reportId, String notes);
    ValidationResult<Void> warnUser(long reportId, String notes);
    ValidationResult<Void> suspendUser(long reportId, String notes);
    DashboardMetrics getMetrics();
    ReadOnlyObjectProperty<DashboardMetrics> metricsProperty();
    ObservableList<DailyActivity> getActivityTrend();
    /** Inclusive start, exclusive end, UTC chart days. Invalid ranges leave current projections unchanged. */
    ValidationResult<Void> setDateRange(Instant fromInclusive, Instant toExclusive);
}
