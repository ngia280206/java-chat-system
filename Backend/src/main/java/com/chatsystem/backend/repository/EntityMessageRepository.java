package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.MessageInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class EntityMessageRepository {
    private static final String THREAD_ACCESS = """
            FROM chat.entity_threads t JOIN chat.entities e USING (entity_id)
            """ + EntityThreadRepository.ACTOR_SCOPE;
    private static final String ACCESSIBLE_THREAD = """
            WITH accessible AS (
                SELECT t.thread_id, t.last_sequence, actor.user_id
            """ + THREAD_ACCESS + " WHERE t.thread_id = ? AND " + EntityThreadRepository.CAN_READ + """
                FOR UPDATE OF t
            )
            """;
    private static final String VISIBLE_MESSAGES = "SELECT m.* " + THREAD_ACCESS + """
            JOIN chat.entity_messages m USING (thread_id)
            LEFT JOIN chat.entity_thread_reads r ON r.thread_id = t.thread_id AND r.user_id = actor.user_id
            WHERE t.thread_id = ? AND
            """ + EntityThreadRepository.CAN_READ + " AND " + EntityThreadRepository.VISIBLE_MESSAGE;

    private final ConnectionFactory factory;

    public EntityMessageRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public MessageInfo append(Connection tx, long threadId, long senderId, Long entityId, String content)
            throws SQLException {
        // For a requester reply to a resolved thread, the service also requeues it before commit.
        String sql = """
                WITH advanced AS (
                    UPDATE chat.entity_threads t SET last_sequence = t.last_sequence + 1
                    FROM chat.entities e, chat.users actor, (SELECT CAST(? AS bigint) AS entity_id) scope
                    WHERE t.thread_id = ? AND e.entity_id = t.entity_id AND e.enabled
                        AND actor.user_id = ? AND actor.status = 'ACTIVE' AND
                """ + EntityThreadRepository.CAN_READ + """
                        AND (scope.entity_id IS NULL OR t.status = 'ASSIGNED')
                    RETURNING t.thread_id, t.last_sequence, actor.user_id, scope.entity_id
                )
                INSERT INTO chat.entity_messages (thread_id, message_seq, sender_id, on_behalf_of_entity_id, content)
                SELECT thread_id, last_sequence, user_id, entity_id, ? FROM advanced
                RETURNING *
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setObject(1, entityId, Types.BIGINT);
            statement.setLong(2, threadId);
            statement.setLong(3, senderId);
            statement.setString(4, content);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Sender cannot reply to this thread.", "42501");
                return mapMessage(result);
            }
        }
    }

    public List<MessageInfo> page(long actorId, long threadId, Long before, Long after, int limit) throws SQLException {
        return page(actorId, threadId, null, before, after, limit);
    }

    public List<MessageInfo> page(long actorId, long threadId, Long actingEntityId, Long before, Long after, int limit)
            throws SQLException {
        if (before != null && after != null) throw new IllegalArgumentException("Use only one message cursor.");
        if ((before != null && before <= 0) || (after != null && after < 0)) {
            throw new IllegalArgumentException("Invalid message cursor.");
        }
        validateLimit(limit);
        Long cursor = after == null ? before : after;
        String sql = VISIBLE_MESSAGES;
        if (after != null) {
            sql += " AND m.message_seq > ? ORDER BY m.message_seq ASC LIMIT ?";
        } else {
            if (before != null) sql += " AND m.message_seq < ?";
            sql += " ORDER BY m.message_seq DESC LIMIT ?";
        }
        try (var connection = factory.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            statement.setLong(3, threadId);
            if (cursor != null) statement.setLong(4, cursor);
            statement.setInt(cursor == null ? 4 : 5, limit);
            try (var result = statement.executeQuery()) {
                return mapMessages(result);
            }
        }
    }

    public List<MessageInfo> search(long actorId, long threadId, String query, int limit) throws SQLException {
        return search(actorId, threadId, null, query, limit);
    }

    public List<MessageInfo> search(long actorId, long threadId, Long actingEntityId, String query, int limit)
            throws SQLException {
        if (query == null || query.isBlank()) throw new IllegalArgumentException("Search text cannot be empty.");
        validateLimit(limit);
        String sql = VISIBLE_MESSAGES + " AND strpos(lower(m.content), lower(?)) > 0 ORDER BY m.message_seq DESC LIMIT ?";
        try (var connection = factory.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            statement.setLong(3, threadId);
            statement.setString(4, query.strip());
            statement.setInt(5, limit);
            try (var result = statement.executeQuery()) {
                return mapMessages(result);
            }
        }
    }

    public void markRead(Connection tx, long actorId, long threadId, long throughSeq) throws SQLException {
        markRead(tx, actorId, threadId, null, throughSeq);
    }

    public void markRead(Connection tx, long actorId, long threadId, Long actingEntityId, long throughSeq)
            throws SQLException {
        if (throughSeq < 0) throw new IllegalArgumentException("Message sequence cannot be negative.");
        String sql = ACCESSIBLE_THREAD + """
                INSERT INTO chat.entity_thread_reads AS r (thread_id, user_id, read_through_seq)
                SELECT thread_id, user_id, LEAST(?, last_sequence) FROM accessible
                ON CONFLICT (thread_id, user_id) DO UPDATE SET
                    read_through_seq = GREATEST(r.read_through_seq, EXCLUDED.read_through_seq)
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            statement.setLong(3, threadId);
            statement.setLong(4, throughSeq);
            if (statement.executeUpdate() == 0) throw new SQLException("Thread is unavailable.", "42501");
        }
    }

    public void hide(Connection tx, long actorId, long threadId, List<Long> ids) throws SQLException {
        hide(tx, actorId, threadId, null, ids);
    }

    public void hide(Connection tx, long actorId, long threadId, Long actingEntityId, List<Long> ids) throws SQLException {
        if (ids == null || ids.isEmpty() || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("Choose valid message IDs.");
        }
        var uniqueIds = new LinkedHashSet<>(ids);
        String sql = ACCESSIBLE_THREAD + """
                , matched AS (
                    SELECT a.user_id, m.message_id
                    FROM accessible a JOIN chat.entity_messages m USING (thread_id)
                    LEFT JOIN chat.entity_thread_reads r ON r.thread_id = a.thread_id AND r.user_id = a.user_id
                    WHERE m.message_id = ANY(?) AND m.message_seq > COALESCE(r.cleared_through_seq, 0)
                ), inserted AS (
                    INSERT INTO chat.entity_hidden_messages (user_id, message_id)
                    SELECT user_id, message_id FROM matched WHERE (SELECT count(*) FROM matched) = ?
                    ON CONFLICT (user_id, message_id) DO NOTHING
                )
                SELECT count(*) FROM matched
                """;
        var messageIds = tx.createArrayOf("bigint", uniqueIds.toArray(Long[]::new));
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            statement.setLong(3, threadId);
            statement.setArray(4, messageIds);
            statement.setInt(5, uniqueIds.size());
            try (var result = statement.executeQuery()) {
                result.next();
                if (result.getLong(1) != uniqueIds.size()) {
                    throw new SQLException("One or more messages are unavailable in this thread.", "42501");
                }
            }
        } finally {
            messageIds.free();
        }
    }

    public long clear(Connection tx, long actorId, long threadId) throws SQLException {
        return clear(tx, actorId, threadId, null);
    }

    public long clear(Connection tx, long actorId, long threadId, Long actingEntityId) throws SQLException {
        String sql = ACCESSIBLE_THREAD + """
                INSERT INTO chat.entity_thread_reads AS r (thread_id, user_id, read_through_seq, cleared_through_seq)
                SELECT thread_id, user_id, last_sequence, last_sequence FROM accessible
                ON CONFLICT (thread_id, user_id) DO UPDATE SET
                    read_through_seq = GREATEST(r.read_through_seq, EXCLUDED.read_through_seq),
                    cleared_through_seq = GREATEST(r.cleared_through_seq, EXCLUDED.cleared_through_seq)
                RETURNING cleared_through_seq
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            statement.setLong(3, threadId);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Thread is unavailable.", "42501");
                return result.getLong(1);
            }
        }
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > 200) throw new IllegalArgumentException("Page size must be between 1 and 200.");
    }

    private static List<MessageInfo> mapMessages(ResultSet result) throws SQLException {
        List<MessageInfo> messages = new ArrayList<>();
        while (result.next()) messages.add(mapMessage(result));
        return messages;
    }

    private static MessageInfo mapMessage(ResultSet result) throws SQLException {
        return new MessageInfo(result.getLong("message_id"), result.getLong("thread_id"), result.getLong("sender_id"),
                result.getLong("message_seq"), result.getString("content"), result.getTimestamp("sent_at").toInstant(),
                result.getObject("on_behalf_of_entity_id", Long.class));
    }
}
