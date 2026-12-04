package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.KeyEnvelope;
import com.chatsystem.backend.model.UserInfo;

public class ConversationRepository {
    private final ConnectionFactory factory;

    public ConversationRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public List<ConversationInfo> findByUser(long actorId) throws SQLException {
        String sql = """
                SELECT c.conversation_id, c.type, c.created_by, c.created_at,
                       COALESCE(c.name, '') AS name, c.description, c.encryption_mode
                FROM chat.conversations c
                JOIN chat.conversation_members cm ON c.conversation_id = cm.conversation_id
                WHERE cm.user_id = ? AND cm.left_at IS NULL
                ORDER BY c.created_at DESC, c.conversation_id DESC
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<ConversationInfo> conversations = new ArrayList<>();
                while (result.next()) {
                    conversations.add(mapConversationRow(connection, result, actorId));
                }
                return conversations;
            }
        }
    }

    public ConversationInfo findById(long actorId, long conversationId) throws SQLException {
        try (Connection connection = factory.getConnection()) {
            return findById(connection, actorId, conversationId);
        }
    }

    public boolean isMember(long actorId, long conversationId) throws SQLException {
        String sql = """
                SELECT 1 FROM chat.conversation_members
                WHERE user_id = ? AND conversation_id = ? AND left_at IS NULL
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, conversationId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public ConversationInfo createDirect(long actorId, long targetId) throws SQLException {
        String sql = "SELECT chat.create_direct_conversation(?, ?)";
        try (Connection connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long conversationId;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, actorId);
                    statement.setLong(2, targetId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new SQLException("Failed to create direct conversation.");
                        }
                        conversationId = result.getLong(1);
                    }
                }
                ConversationInfo conversation = findById(connection, actorId, conversationId);
                if (conversation == null) {
                    throw new SQLException("Created conversation could not be loaded.");
                }
                connection.commit();
                return conversation;
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public ConversationInfo createGroup(long actorId, String name, String description,
                                        List<Long> memberIds) throws SQLException {
        return createGroup(actorId, name, description, memberIds, "NONE", null);
    }

    public ConversationInfo createGroup(long actorId, String name, String description,
                                        List<Long> memberIds, List<KeyEnvelope> envelopes) throws SQLException {
        return createGroup(actorId, name, description, memberIds, "E2EE", envelopes);
    }

    private ConversationInfo createGroup(long actorId, String name, String description,
                                         List<Long> memberIds, String encryptionMode,
                                         List<KeyEnvelope> envelopes) throws SQLException {
        if (memberIds == null || memberIds.isEmpty()) {
            throw new SQLException("Select at least one other group member.");
        }

        String sql = "SELECT chat.create_group(?, ?, ?, ?::chat.encryption_mode)";
        try (Connection connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                // Use the same pair locks as block/unblock until the group is committed.
                List<Long> selected = new ArrayList<>(memberIds);
                Collections.sort(selected);
                for (long memberId : selected) {
                    if (memberId == actorId) {
                        continue;
                    }
                    try (PreparedStatement lock = connection.prepareStatement("SELECT chat.lock_user_pair(?, ?)")) {
                        lock.setLong(1, actorId);
                        lock.setLong(2, memberId);
                        lock.execute();
                    }
                    try (PreparedStatement check = connection.prepareStatement("SELECT chat.pair_is_blocked(?, ?)")) {
                        check.setLong(1, actorId);
                        check.setLong(2, memberId);
                        try (ResultSet result = check.executeQuery()) {
                            if (result.next() && result.getBoolean(1)) {
                                throw new SQLException("This pair is blocked.", "23514");
                            }
                        }
                    }
                }
                long conversationId;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    var members = connection.createArrayOf("bigint", memberIds.toArray(new Long[0]));
                    try {
                        statement.setLong(1, actorId);
                        statement.setString(2, name);
                        statement.setArray(3, members);
                        statement.setString(4, encryptionMode);
                        try (ResultSet result = statement.executeQuery()) {
                            if (!result.next()) {
                                throw new SQLException("Failed to create group.");
                            }
                            conversationId = result.getLong(1);
                        }
                    } finally {
                        members.free();
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE chat.conversations SET description = ? WHERE conversation_id = ?")) {
                    statement.setString(1, description);
                    statement.setLong(2, conversationId);
                    statement.executeUpdate();
                }
                if ("E2EE".equals(encryptionMode)) {
                    new GroupKeyRepository(factory).saveVersion(connection, actorId, conversationId, 0, envelopes);
                }
                ConversationInfo conversation = findById(connection, actorId, conversationId);
                if (conversation == null) {
                    throw new SQLException("Created group could not be loaded.");
                }
                connection.commit();
                return conversation;
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public void updateGroup(long actorId, long groupId, String name, String description) throws SQLException {
        try (var connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                requireAdmin(connection, actorId, groupId);
                try (var statement = connection.prepareStatement(
                        "UPDATE chat.conversations SET name = btrim(?), description = ? WHERE conversation_id = ?")) {
                    statement.setString(1, name);
                    statement.setString(2, description);
                    statement.setLong(3, groupId);
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public void addMember(long actorId, long groupId, long userId, int expectedVersion,
                          List<KeyEnvelope> envelopes) throws SQLException {
        changeMember(actorId, groupId, userId, expectedVersion, envelopes, true);
    }

    public void removeMember(long actorId, long groupId, long userId, int expectedVersion,
                             List<KeyEnvelope> envelopes) throws SQLException {
        changeMember(actorId, groupId, userId, expectedVersion, envelopes, false);
    }

    private void changeMember(long actorId, long groupId, long userId, int expectedVersion,
                              List<KeyEnvelope> envelopes, boolean adding) throws SQLException {
        try (var connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                requireAdmin(connection, actorId, groupId);
                if (adding) {
                    // Coordinate adding a member with the existing block/unblock pair lock.
                    try (var statement = connection.prepareStatement("SELECT chat.lock_user_pair(?, ?)")) {
                        statement.setLong(1, actorId);
                        statement.setLong(2, userId);
                        statement.execute();
                    }
                    try (var statement = connection.prepareStatement("SELECT chat.pair_is_blocked(?, ?)")) {
                        statement.setLong(1, actorId);
                        statement.setLong(2, userId);
                        try (var result = statement.executeQuery()) {
                            if (result.next() && result.getBoolean(1)) throw new SQLException("This pair is blocked.", "23514");
                        }
                    }
                    try (var statement = connection.prepareStatement("""
                            SELECT 1 FROM chat.conversation_members
                            WHERE conversation_id = ? AND user_id = ? AND left_at IS NULL
                            """)) {
                        statement.setLong(1, groupId);
                        statement.setLong(2, userId);
                        try (var result = statement.executeQuery()) {
                            if (result.next()) throw new SQLException("User is already a current member.", "23505");
                        }
                    }
                }
                String sql = adding ? "SELECT chat.add_group_member(?, ?, ?)" : "SELECT chat.remove_group_member(?, ?, ?)";
                try (var statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, actorId);
                    statement.setLong(2, groupId);
                    statement.setLong(3, userId);
                    statement.execute();
                }
                if (adding) {
                    try (var statement = connection.prepareStatement("""
                            UPDATE chat.conversation_members SET history_cleared_through_seq =
                                (SELECT COALESCE(max(message_seq), 0) FROM chat.messages WHERE conversation_id = ?)
                            WHERE conversation_id = ? AND user_id = ?
                            """)) {
                        statement.setLong(1, groupId);
                        statement.setLong(2, groupId);
                        statement.setLong(3, userId);
                        statement.executeUpdate();
                    }
                }
                try (var statement = connection.prepareStatement(
                        "SELECT encryption_mode FROM chat.conversations WHERE conversation_id = ?")) {
                    statement.setLong(1, groupId);
                    try (var result = statement.executeQuery()) {
                        if (result.next() && "E2EE".equals(result.getString(1))) {
                            new GroupKeyRepository(factory).saveVersion(connection, actorId, groupId, expectedVersion, envelopes);
                        }
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public void changeRole(long actorId, long groupId, long userId, String role) throws SQLException {
        try (var connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (var statement = connection.prepareStatement("SELECT chat.change_group_role(?, ?, ?, ?::chat.group_role)")) {
                    statement.setLong(1, actorId);
                    statement.setLong(2, groupId);
                    statement.setLong(3, userId);
                    statement.setString(4, role);
                    statement.execute();
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public void rotateKey(long actorId, long groupId, int expectedVersion,
                          List<KeyEnvelope> envelopes) throws SQLException {
        try (var connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                new GroupKeyRepository(factory).saveVersion(connection, actorId, groupId, expectedVersion, envelopes);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    private void requireAdmin(Connection connection, long actorId, long groupId) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT chat.require_group_admin(?, ?)")) {
            statement.setLong(1, actorId);
            statement.setLong(2, groupId);
            statement.execute();
        }
    }

    public List<Map<String, Object>> findMembers(long actorId, long groupId) throws SQLException {
        String sql = """
                SELECT cm.conversation_id, cm.group_role, cm.joined_at,
                       u.user_id, u.username, u.email, u.full_name, u.address,
                       u.date_of_birth, u.gender, u.system_role, u.status,
                       u.created_at, u.deleted_at
                FROM chat.conversation_members cm
                JOIN chat.conversations c ON c.conversation_id = cm.conversation_id
                JOIN chat.users u ON u.user_id = cm.user_id
                WHERE cm.conversation_id = ? AND c.type = 'GROUP' AND cm.left_at IS NULL
                    AND EXISTS (
                        SELECT 1 FROM chat.conversation_members actor
                        WHERE actor.conversation_id = cm.conversation_id
                            AND actor.user_id = ? AND actor.left_at IS NULL
                    )
                ORDER BY cm.joined_at, u.user_id
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);
            statement.setLong(2, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<Map<String, Object>> members = new ArrayList<>();
                while (result.next()) {
                    UserInfo user = mapUserRow(result);
                    Map<String, Object> member = new HashMap<>();
                    member.put("conversationId", result.getLong("conversation_id"));
                    member.put("userId", user.getId());
                    member.put("role", result.getString("group_role"));
                    member.put("joinedAt", result.getTimestamp("joined_at").toInstant());
                    member.put("leftAt", null);
                    member.put("user", user.toMap());
                    members.add(member);
                }
                return members;
            }
        }
    }

    private ConversationInfo findById(Connection connection, long actorId,
                                      long conversationId) throws SQLException {
        String sql = """
                SELECT c.conversation_id, c.type, c.created_by, c.created_at,
                       COALESCE(c.name, '') AS name, c.description, c.encryption_mode
                FROM chat.conversations c
                JOIN chat.conversation_members cm ON c.conversation_id = cm.conversation_id
                WHERE cm.user_id = ? AND c.conversation_id = ? AND cm.left_at IS NULL
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, conversationId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapConversationRow(connection, result, actorId);
                }
                return null;
            }
        }
    }

    private ConversationInfo mapConversationRow(Connection connection, ResultSet result,
                                                long actorId) throws SQLException {
        long id = result.getLong("conversation_id");
        String type = result.getString("type");
        UserInfo peer = null;
        if ("DIRECT".equals(type)) {
            peer = findPeer(connection, actorId, id);
        }

        String preview = "";
        Instant lastMessageAt = null;
        // Reuse the visibility rules for hidden messages and cleared history.
        String sql = "SELECT content, sent_at FROM chat.get_visible_messages(?, ?, 1, NULL)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, id);
            try (ResultSet message = statement.executeQuery()) {
                if (message.next()) {
                    preview = message.getString("content");
                    if (preview == null) {
                        preview = "Encrypted message";
                    }
                    lastMessageAt = message.getTimestamp("sent_at").toInstant();
                }
            }
        }

        return new ConversationInfo(id, type, result.getLong("created_by"),
                result.getTimestamp("created_at").toInstant(), result.getString("name"),
                result.getString("description"), peer, preview, lastMessageAt, result.getString("encryption_mode"));
    }

    private UserInfo findPeer(Connection connection, long actorId,
                              long conversationId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.username, u.email, u.full_name, u.address,
                       u.date_of_birth, u.gender, u.system_role, u.status,
                       u.created_at, u.deleted_at
                FROM chat.users u
                JOIN chat.conversation_members cm ON cm.user_id = u.user_id
                WHERE cm.conversation_id = ? AND cm.user_id <> ? AND cm.left_at IS NULL
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            statement.setLong(2, actorId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapUserRow(result);
                }
                return null;
            }
        }
    }

    private UserInfo mapUserRow(ResultSet result) throws SQLException {
        Timestamp deletedAt = result.getTimestamp("deleted_at");
        Instant deletedInstant = null;
        if (deletedAt != null) {
            deletedInstant = deletedAt.toInstant();
        }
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
                deletedInstant);
    }

    private void rollbackAfterFailure(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
