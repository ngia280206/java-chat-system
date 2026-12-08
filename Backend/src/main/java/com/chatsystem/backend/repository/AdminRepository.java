package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.GroupRole;
import com.chatsystem.backend.model.UserInfo;

public class AdminRepository {
    private final ConnectionFactory connectionFactory;

    public AdminRepository(ConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    private UserInfo mapRow(ResultSet result) throws SQLException {
        var deletedAt = result.getTimestamp("deleted_at");
        return new UserInfo(
                result.getLong("user_id"),
                result.getString("username"),
                result.getString("email"),
                result.getString("full_name"),
                result.getString("address"),
                result.getObject("date_of_birth", LocalDate.class),
                result.getString("gender"),
                result.getString("system_role"),
                result.getString("status"),
                result.getTimestamp("created_at").toInstant(),
                deletedAt == null ? null : deletedAt.toInstant()
        );
    }

    public List<UserInfo> findUsers(Filter filter) throws SQLException {
        if (filter == null) throw new IllegalArgumentException("User filter is required.");
        validatePage(filter.page(), filter.pageSize());
        String sort = filter.sort() == null ? "NAME" : filter.sort();
        String order = switch (sort) {
            case "NAME" -> "lower(u.full_name), u.user_id";
            case "NEWEST" -> "u.created_at DESC, u.user_id";
            case "RECENT_LOGIN" -> "l.last_login_at DESC NULLS LAST, u.user_id";
            default -> throw new IllegalArgumentException("Unsupported user sort.");
        };
        String sql = """
                SELECT u.user_id, u.username, u.email, u.full_name, u.address,
                       u.date_of_birth, u.gender, u.system_role, u.status, u.created_at, u.deleted_at
                FROM chat.users u
                LEFT JOIN chat.v_user_last_login l ON l.user_id = u.user_id
                WHERE (strpos(lower(u.full_name), lower(?)) > 0
                    OR strpos(lower(u.username), lower(?)) > 0)
                    AND (CAST(? AS chat.user_status) IS NULL OR u.status = CAST(? AS chat.user_status))
                ORDER BY %s
                LIMIT ? OFFSET ?
                """.formatted(order);
        String query = filter.query() == null ? "" : filter.query().strip();
        String status = filter.status() == null ? null : filter.status().name();
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query);
            statement.setString(2, query);
            statement.setString(3, status);
            statement.setString(4, status);
            statement.setInt(5, filter.pageSize());
            statement.setLong(6, (long) filter.page() * filter.pageSize());
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> users = new ArrayList<>();
                while (result.next()) users.add(mapRow(result));
                return users;
            }
        }
    }

    public UserInfo updateUser(long userId, AccountForm form) throws SQLException {
        String sql = """
                UPDATE chat.users
                SET username = ?, email = ?, full_name = ?,
                    address = ?, date_of_birth = ?, gender = ?
                WHERE user_id = ? AND status <> 'DELETED'
                RETURNING user_id, username, email, full_name, address,
                          date_of_birth, gender, system_role, status, created_at, deleted_at
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, form.username());
            statement.setString(2, form.email());
            statement.setString(3, form.fullName());
            statement.setString(4, form.address());
            statement.setObject(5, form.dateOfBirth(), java.sql.Types.DATE);
            statement.setString(6, form.gender());
            statement.setLong(7, userId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? mapRow(result) : null;
            }
        }
    }

    public void softDeleteUser(long userId) throws SQLException {
        String sql = """
                UPDATE chat.users SET status = 'DELETED', deleted_at = NOW()
                WHERE user_id = ? AND status <> 'DELETED'
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Tài khoản không tồn tại hoặc đã bị xóa.", "23514");
            }
        }
    }

    public void setLocked(long adminId, long userId, boolean locked) throws SQLException {
        setLocked(adminId, userId, locked, null);
    }

    public void setLocked(long adminId, long userId, boolean locked, String reason) throws SQLException {
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT chat.set_account_locked(?, ?, ?, ?)")) {
            statement.setLong(1, adminId);
            statement.setLong(2, userId);
            statement.setBoolean(3, locked);
            statement.setString(4, reason);
            statement.execute();
        }
    }

    public List<LoginRow> findLogins(Long userId) throws SQLException {
        String sql = """
                SELECT l.login_id, l.user_id, u.username, u.full_name, l.logged_in_at
                FROM chat.login_history l
                JOIN chat.users u ON u.user_id = l.user_id
                WHERE (CAST(? AS bigint) IS NULL OR l.user_id = ?)
                ORDER BY l.logged_in_at DESC, l.login_id DESC
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, userId, java.sql.Types.BIGINT);
            statement.setObject(2, userId, java.sql.Types.BIGINT);
            try (ResultSet result = statement.executeQuery()) {
                List<LoginRow> logins = new ArrayList<>();
                while (result.next()) {
                    logins.add(new LoginRow(result.getLong("login_id"), result.getLong("user_id"),
                            result.getString("username"), result.getString("full_name"),
                            result.getTimestamp("logged_in_at").toInstant()));
                }
                return logins;
            }
        }
    }

    public List<UserInfo> findFriends(long userId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.username, u.email, u.full_name, u.address,
                       u.date_of_birth, u.gender, u.system_role, u.status, u.created_at, u.deleted_at
                FROM chat.friendships f
                JOIN chat.users u ON u.user_id =
                    CASE WHEN f.user_id_1 = ? THEN f.user_id_2 ELSE f.user_id_1 END
                WHERE f.user_id_1 = ? OR f.user_id_2 = ?
                ORDER BY lower(u.full_name), u.user_id
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, userId);
            statement.setLong(3, userId);
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> friends = new ArrayList<>();
                while (result.next()) friends.add(mapRow(result));
                return friends;
            }
        }
    }

    public List<ConversationInfo> findGroups(GroupFilter filter) throws SQLException {
        if (filter == null) throw new IllegalArgumentException("Group filter is required.");
        validatePage(filter.page(), filter.pageSize());
        String sort = filter.sort() == null ? "NAME" : filter.sort();
        String order = switch (sort) {
            case "NAME" -> "lower(g.name), g.conversation_id";
            case "NEWEST" -> "g.created_at DESC, g.conversation_id";
            case "MEMBER_COUNT" -> "g.member_count DESC, g.conversation_id";
            default -> throw new IllegalArgumentException("Unsupported group sort.");
        };
        String sql = """
                SELECT g.conversation_id, g.name, g.created_by, g.created_at, g.encryption_mode, c.description
                FROM chat.v_group_summary g
                JOIN chat.conversations c ON c.conversation_id = g.conversation_id
                WHERE strpos(lower(g.name), lower(?)) > 0
                ORDER BY %s
                LIMIT ? OFFSET ?
                """.formatted(order);
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, filter.query() == null ? "" : filter.query().strip());
            statement.setInt(2, filter.pageSize());
            statement.setLong(3, (long) filter.page() * filter.pageSize());
            try (ResultSet result = statement.executeQuery()) {
                List<ConversationInfo> groups = new ArrayList<>();
                while (result.next()) groups.add(mapGroupRow(result));
                return groups;
            }
        }
    }

    public ConversationInfo findGroup(long groupId) throws SQLException {
        String sql = """
                SELECT g.conversation_id, g.name, g.created_by, g.created_at, g.encryption_mode, c.description
                FROM chat.v_group_summary g
                JOIN chat.conversations c ON c.conversation_id = g.conversation_id
                WHERE g.conversation_id = ?
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? mapGroupRow(result) : null;
            }
        }
    }

    private ConversationInfo mapGroupRow(ResultSet result) throws SQLException {
        return new ConversationInfo(result.getLong("conversation_id"), "GROUP", result.getLong("created_by"),
                result.getTimestamp("created_at").toInstant(), result.getString("name"),
                result.getString("description"), null, "", null, result.getString("encryption_mode"));
    }

    public List<MemberRow> findMembers(long groupId) throws SQLException {
        String sql = """
                SELECT cm.conversation_id, cm.user_id, u.username, u.full_name, cm.group_role, cm.joined_at
                FROM chat.conversation_members cm
                JOIN chat.conversations c ON c.conversation_id = cm.conversation_id
                JOIN chat.users u ON u.user_id = cm.user_id
                WHERE cm.conversation_id = ? AND c.type = 'GROUP' AND cm.left_at IS NULL
                ORDER BY cm.joined_at, cm.user_id
                """;
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);
            try (ResultSet result = statement.executeQuery()) {
                List<MemberRow> members = new ArrayList<>();
                while (result.next()) {
                    members.add(new MemberRow(result.getLong("conversation_id"), result.getLong("user_id"),
                            result.getString("username"), result.getString("full_name"),
                            GroupRole.valueOf(result.getString("group_role")), result.getTimestamp("joined_at").toInstant()));
                }
                return members;
            }
        }
    }

    public List<Map<String, Object>> findUserActivity(long userId) throws SQLException {
        return findActivity(userId, false);
    }

    public List<Map<String, Object>> findGroupActivity(long groupId) throws SQLException {
        return findActivity(groupId, true);
    }

    private List<Map<String, Object>> findActivity(long id, boolean group) throws SQLException {
        String condition = group ? "a.conversation_id = ? AND c.type = 'GROUP'" : "a.user_id = ?";
        String sql = """
                SELECT a.activity_id, a.user_id, a.event_type, a.conversation_id, a.occurred_at
                FROM chat.activity_logs a
                LEFT JOIN chat.conversations c ON c.conversation_id = a.conversation_id
                WHERE %s
                ORDER BY a.occurred_at DESC, a.activity_id DESC
                """.formatted(condition);
        try (Connection connection = connectionFactory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                List<Map<String, Object>> events = new ArrayList<>();
                while (result.next()) {
                    Map<String, Object> event = new HashMap<>();
                    event.put("id", result.getLong("activity_id"));
                    event.put("userId", result.getLong("user_id"));
                    event.put("type", result.getString("event_type"));
                    event.put("conversationId", result.getObject("conversation_id", Long.class));
                    event.put("occurredAt", result.getTimestamp("occurred_at").toInstant());
                    events.add(event);
                }
                return events;
            }
        }
    }

    private void validatePage(int page, int pageSize) {
        if (page < 0 || pageSize <= 0) {
            throw new IllegalArgumentException("Page must be nonnegative and page size must be positive.");
        }
    }
}
