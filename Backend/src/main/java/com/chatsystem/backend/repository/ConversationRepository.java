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
import com.chatsystem.backend.model.UserInfo;

public class ConversationRepository {
    private final ConnectionFactory factory;

    public ConversationRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public List<ConversationInfo> findByUser(long actorId) throws SQLException {
        String sql = """
                SELECT c.conversation_id, c.type, c.created_by, c.created_at,
                       COALESCE(c.name, '') AS name, c.description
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
        if (memberIds == null || memberIds.isEmpty()) {
            throw new SQLException("Select at least one other group member.");
        }

        String sql = "SELECT chat.create_group(?, ?, ?)";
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
                       COALESCE(c.name, '') AS name, c.description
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
                result.getString("description"), peer, preview, lastMessageAt);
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
