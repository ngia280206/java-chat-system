package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.chatsystem.backend.model.*;
import com.chatsystem.backend.model.AdminStats.*;
import com.chatsystem.backend.repository.*;

public class AdminService {
    private final AdminRepository admin;
    private final UserRepository users;
    private final StatisticsRepository statistics;
    private final SessionService sessions;
    private final EntityService entities;

    public AdminService(AdminRepository admin, UserRepository users, StatisticsRepository statistics, SessionService sessions) {
        this(admin, users, statistics, sessions, null);
    }

    public AdminService(AdminRepository admin, UserRepository users, StatisticsRepository statistics, SessionService sessions,
                        EntityService entities) {
        this.admin = admin;
        this.users = users;
        this.statistics = statistics;
        this.sessions = sessions;
        this.entities = entities;
    }

    public UserInfo createUser(String token, AccountForm form, String initialPassword) throws SQLException {
        requireAdmin(token);
        AccountForm profile = validateForm(form);
        AuthService.validatePassword(initialPassword);
        String hash = BCrypt.withDefaults().hashToString(12, initialPassword.toCharArray());
        UserAccount user = users.create(profile.username(), profile.email(), hash, profile.fullName(),
                profile.dateOfBirth(), profile.gender(), profile.address(), SystemRole.USER);
        if (user == null) throw new SQLException("Created account could not be loaded.");
        return UserInfo.from(user);
    }

    public UserInfo updateUser(String token, long userId, AccountForm form) throws SQLException {
        requireAdmin(token);
        requireTarget(userId);
        UserInfo user = admin.updateUser(userId, validateForm(form));
        if (user == null) throw new SQLException("Account is missing or deleted.", "02000");
        return user;
    }

    public void deleteUser(String token, long userId) throws SQLException {
        UserAccount actor = requireAdmin(token);
        if (actor.getId() == userId) throw new SQLException("Cannot delete your own account.", "42501");
        requireTarget(userId);
        admin.softDeleteUser(userId);
        sessions.invalidateUserSessions(userId);
        if (entities != null) entities.onAccountUnavailable(userId);
    }

    public void setLocked(String token, long userId, boolean locked) throws SQLException {
        setLocked(token, userId, locked, null);
    }

    public void setLocked(String token, long userId, boolean locked, String reason) throws SQLException {
        UserAccount actor = requireAdmin(token);
        requireTarget(userId);
        if (locked && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Enter a moderation decision before restricting this account.");
        }
        admin.setLocked(actor.getId(), userId, locked, reason == null ? null : reason.strip());
        if (locked) {
            sessions.invalidateUserSessions(userId);
            if (entities != null) entities.onAccountUnavailable(userId);
        }
    }

    public void setPassword(String token, long userId, String password) throws SQLException {
        requireAdmin(token);
        requireTarget(userId);
        AuthService.validatePassword(password);
        String hash = BCrypt.withDefaults().hashToString(12, password.toCharArray());
        if (!users.updatePasswordHash(userId, hash)) throw new SQLException("Account is unavailable.", "02000");
        sessions.invalidateUserSessions(userId);
    }

    public UserInfo getUser(String token, long userId) throws SQLException {
        requireAdmin(token);
        requireId(userId);
        UserAccount user = users.findById(userId);
        if (user == null) throw new SQLException("Account does not exist.", "02000");
        return UserInfo.from(user);
    }

    public List<UserInfo> listUsers(String token, Filter filter) throws SQLException {
        requireAdmin(token);
        return admin.findUsers(filter);
    }

    public List<LoginRow> listLogins(String token, Long userId) throws SQLException {
        requireAdmin(token);
        if (userId != null) requireId(userId);
        return admin.findLogins(userId);
    }

    public List<UserInfo> listFriends(String token, long userId) throws SQLException {
        requireAdmin(token);
        requireId(userId);
        return admin.findFriends(userId);
    }

    public List<ConversationInfo> listGroups(String token, GroupFilter filter) throws SQLException {
        requireAdmin(token);
        return admin.findGroups(filter);
    }

    public ConversationInfo getGroup(String token, long groupId) throws SQLException {
        requireAdmin(token);
        requireId(groupId);
        ConversationInfo group = admin.findGroup(groupId);
        if (group == null) throw new SQLException("Group does not exist.", "02000");
        return group;
    }

    public List<MemberRow> listMembers(String token, long groupId) throws SQLException {
        requireAdmin(token);
        requireId(groupId);
        return admin.findMembers(groupId);
    }

    public List<Map<String, Object>> getUserActivity(String token, long userId) throws SQLException {
        requireAdmin(token);
        requireId(userId);
        return admin.findUserActivity(userId);
    }

    public List<Map<String, Object>> getGroupActivity(String token, long groupId) throws SQLException {
        requireAdmin(token);
        requireId(groupId);
        return admin.findGroupActivity(groupId);
    }

    public List<UserInfo> findRegistrations(String token, StatsFilter filter) throws SQLException {
        requireAdmin(token);
        return statistics.findRegistrations(filter);
    }

    public List<FriendRow> findFriendCounts(String token, StatsFilter filter) throws SQLException {
        requireAdmin(token);
        return statistics.findFriendCounts(filter);
    }

    public List<ActivityRow> findActivity(String token, StatsFilter filter) throws SQLException {
        requireAdmin(token);
        return statistics.findActivity(filter);
    }

    public List<MonthRow> findMonths(String token, int year) throws SQLException {
        requireAdmin(token);
        return statistics.findMonths(year);
    }

    public Map<String, Object> getDashboard(String token, Instant from, Instant until) throws SQLException {
        requireAdmin(token);
        return statistics.getDashboard(from, until);
    }

    private UserAccount requireAdmin(String token) throws SQLException {
        UserAccount actor = sessions.requireAdmin(token);
        if (actor != null) return actor;
        if (sessions.requireUser(token) == null) throw new SecurityException("Invalid or expired session token.");
        throw new SQLException("System administrator permission is required.", "42501");
    }

    private void requireTarget(long userId) throws SQLException {
        requireId(userId);
        UserAccount user = users.findById(userId);
        if (user == null || user.getStatus() == UserStatus.DELETED) {
            throw new SQLException("Account is missing or deleted.", "02000");
        }
    }

    private void requireId(long id) {
        if (id <= 0) throw new IllegalArgumentException("Choose a positive ID.");
    }

    private AccountForm validateForm(AccountForm form) {
        if (form == null) throw new IllegalArgumentException("Account profile is required.");
        String username = form.username() == null ? "" : form.username().strip();
        String email = form.email() == null ? "" : form.email().strip().toLowerCase(Locale.ROOT);
        String name = form.fullName() == null ? "" : form.fullName().strip();
        if (username.length() < 3 || username.length() > 64) throw new IllegalArgumentException("Username must have 3–64 characters.");
        if (email.length() > 254 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Invalid email format.");
        }
        if (name.isEmpty() || name.length() > 150) throw new IllegalArgumentException("Full name must have 1–150 characters.");
        if (form.address() != null && form.address().length() > 500) throw new IllegalArgumentException("Address exceeds 500 characters.");
        if (form.gender() != null && form.gender().length() > 32) throw new IllegalArgumentException("Gender exceeds 32 characters.");
        return new AccountForm(username, email, name, form.address(), form.dateOfBirth(), form.gender());
    }
}
