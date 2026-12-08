package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.ConversationInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class EntityThreadRepository {
    static final String ACTOR_SCOPE = """
            JOIN chat.users actor ON actor.user_id = ? AND actor.status = 'ACTIVE'
            CROSS JOIN (SELECT CAST(? AS bigint) AS entity_id) scope
            """;
    static final String CAN_READ = """
            (CASE WHEN scope.entity_id IS NULL THEN t.requester_id = actor.user_id
                ELSE t.entity_id = scope.entity_id AND e.enabled AND t.assigned_responder_id = actor.user_id
                    AND EXISTS (SELECT 1 FROM chat.entity_members member
                        WHERE member.entity_id = t.entity_id AND member.user_id = actor.user_id)
            END)
            """;
    static final String VISIBLE_MESSAGE = """
            m.message_seq > COALESCE(r.cleared_through_seq, 0)
            AND NOT EXISTS (SELECT 1 FROM chat.entity_hidden_messages h
                WHERE h.user_id = actor.user_id AND h.message_id = m.message_id)
            """;
    private static final String THREAD_COLUMNS = """
            t.thread_id, t.entity_id, t.requester_id, t.assigned_responder_id, t.queue_order,
            t.status, t.created_at, e.display_name, e.description, requester.full_name AS requester_name
            """;
    private static final String THREADS = """
            FROM chat.entity_threads t
            JOIN chat.entities e USING (entity_id)
            JOIN chat.users requester ON requester.user_id = t.requester_id
            """;
    private static final String VISIBLE_THREADS = "SELECT " + THREAD_COLUMNS
            + ", preview.content, preview.sent_at, COALESCE(r.read_through_seq, 0) AS read_through_seq "
            + THREADS + ACTOR_SCOPE + """
            LEFT JOIN chat.entity_thread_reads r ON r.thread_id = t.thread_id AND r.user_id = actor.user_id
            LEFT JOIN LATERAL (
                SELECT m.content, m.sent_at FROM chat.entity_messages m
                WHERE m.thread_id = t.thread_id AND
            """ + VISIBLE_MESSAGE + """
                ORDER BY m.message_seq DESC LIMIT 1
            ) preview ON true
            WHERE
            """ + CAN_READ;

    private final ConnectionFactory factory;

    public EntityThreadRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public ConversationInfo openOrFind(Connection tx, long entityId, long requesterId) throws SQLException {
        ConversationInfo existing = findForRequester(tx, entityId, requesterId);
        if (existing != null) return existing;

        String sql = """
                INSERT INTO chat.entity_threads (entity_id, requester_id)
                SELECT e.entity_id, u.user_id FROM chat.entities e
                CROSS JOIN chat.users u
                WHERE e.entity_id = ? AND e.enabled AND u.user_id = ? AND u.status = 'ACTIVE'
                ON CONFLICT (entity_id, requester_id) DO NOTHING
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, entityId);
            statement.setLong(2, requesterId);
            statement.executeUpdate();
        }
        // A separate query sees the winning row when another transaction opened the same thread.
        ConversationInfo thread = findForRequester(tx, entityId, requesterId);
        if (thread == null) throw new SQLException("The entity is unavailable.", "42501");
        return thread;
    }

    private ConversationInfo findForRequester(Connection tx, long entityId, long requesterId) throws SQLException {
        try (var statement = tx.prepareStatement(VISIBLE_THREADS + " AND e.enabled AND t.entity_id = ?")) {
            statement.setLong(1, requesterId);
            statement.setNull(2, Types.BIGINT);
            statement.setLong(3, entityId);
            try (var result = statement.executeQuery()) {
                return result.next() ? mapThread(result, true) : null;
            }
        }
    }

    public ConversationInfo lockThread(Connection tx, long threadId) throws SQLException {
        String sql = "SELECT " + THREAD_COLUMNS + THREADS + " WHERE t.thread_id = ? FOR UPDATE OF t";
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, threadId);
            try (var result = statement.executeQuery()) {
                return result.next() ? mapThread(result, false) : null;
            }
        }
    }

    public List<ConversationInfo> listFor(long actorId, Long actingEntityId) throws SQLException {
        String sql = VISIBLE_THREADS + " ORDER BY COALESCE(preview.sent_at, t.created_at) DESC, t.thread_id DESC";
        try (var connection = factory.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            try (var result = statement.executeQuery()) {
                List<ConversationInfo> threads = new ArrayList<>();
                while (result.next()) threads.add(mapThread(result, true));
                return threads;
            }
        }
    }

    public boolean canRead(Connection connection, long actorId, Long actingEntityId, long threadId)
            throws SQLException {
        String sql = "SELECT 1 " + THREADS + ACTOR_SCOPE + " WHERE t.thread_id = ? AND " + CAN_READ;
        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setObject(2, actingEntityId, Types.BIGINT);
            statement.setLong(3, threadId);
            try (var result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    public List<Long> queuedEntityIdsForResponder(Connection tx, long userId) throws SQLException {
        String sql = """
                SELECT e.entity_id FROM chat.entities e JOIN chat.entity_members m USING (entity_id)
                WHERE m.user_id = ? AND m.on_duty AND e.enabled AND EXISTS (
                    SELECT 1 FROM chat.entity_threads t
                    WHERE t.entity_id = e.entity_id AND t.status = 'QUEUED' AND t.requester_id <> ?
                )
                ORDER BY e.entity_id
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, userId);
            try (var result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong("entity_id"));
                return ids;
            }
        }
    }

    public List<Long> queuedIds(Connection tx, long entityId) throws SQLException {
        String sql = """
                SELECT thread_id FROM chat.entity_threads
                WHERE entity_id = ? AND status = 'QUEUED'
                ORDER BY queue_order, thread_id
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, entityId);
            try (var result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong("thread_id"));
                return ids;
            }
        }
    }

    public long countAssigned(Connection tx, long userId) throws SQLException {
        try (var statement = tx.prepareStatement("""
                SELECT count(*) FROM chat.entity_threads WHERE assigned_responder_id = ? AND status = 'ASSIGNED'
                """)) {
            statement.setLong(1, userId);
            try (var result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    public void updateAssignment(Connection tx, long threadId, Long responderId, String status,
                                 long queueOrder) throws SQLException {
        // The caller locks the thread and checks live presence before assigning.
        if (!writeAssignment(tx, threadId, responderId, status, queueOrder)) {
            throw new SQLException("Thread or assigned responder is unavailable.", "42501");
        }
    }

    public boolean tryAssign(Connection tx, long threadId, long responderId, long queueOrder) throws SQLException {
        return writeAssignment(tx, threadId, responderId, "ASSIGNED", queueOrder);
    }

    private boolean writeAssignment(Connection tx, long threadId, Long responderId, String status,
                                    long queueOrder) throws SQLException {
        String sql = """
                UPDATE chat.entity_threads t SET assigned_responder_id = ?, status = ?, queue_order = ?
                WHERE t.thread_id = ? AND (? <> 'ASSIGNED' OR EXISTS (
                    SELECT 1 FROM chat.entity_members m
                    JOIN chat.users u USING (user_id)
                    JOIN chat.entities e USING (entity_id)
                    WHERE m.entity_id = t.entity_id AND m.user_id = ? AND m.on_duty
                        AND u.status = 'ACTIVE' AND e.enabled
                ))
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setObject(1, responderId, Types.BIGINT);
            statement.setString(2, status);
            statement.setLong(3, queueOrder);
            statement.setLong(4, threadId);
            statement.setString(5, status);
            statement.setObject(6, responderId, Types.BIGINT);
            return statement.executeUpdate() == 1;
        }
    }

    public void requeue(Connection tx, long threadId) throws SQLException {
        String sql = """
                UPDATE chat.entity_threads SET assigned_responder_id = NULL, status = 'QUEUED',
                    queue_order = nextval('chat.entity_queue_order_seq')
                WHERE thread_id = ? AND status IN ('ASSIGNED', 'RESOLVED')
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, threadId);
            statement.executeUpdate();
        }
    }

    public List<Long> invalidAssignedIds(Connection tx, long userId) throws SQLException {
        return invalidAssignedIds(tx, Long.valueOf(userId));
    }

    public List<Long> invalidAssignedIds(Connection tx) throws SQLException {
        return invalidAssignedIds(tx, null);
    }

    private List<Long> invalidAssignedIds(Connection tx, Long userId) throws SQLException {
        String sql = """
                SELECT t.thread_id FROM chat.entity_threads t
                JOIN chat.users u ON u.user_id = t.assigned_responder_id
                WHERE t.status = 'ASSIGNED'
                    AND (CAST(? AS bigint) IS NULL OR t.assigned_responder_id = ?)
                    AND (u.status <> 'ACTIVE' OR NOT EXISTS (
                        SELECT 1 FROM chat.entity_members m
                        WHERE m.entity_id = t.entity_id AND m.user_id = u.user_id
                    ))
                ORDER BY t.queue_order, t.thread_id FOR UPDATE OF t
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setObject(1, userId, Types.BIGINT);
            statement.setObject(2, userId, Types.BIGINT);
            try (var result = statement.executeQuery()) {
                List<Long> ids = new ArrayList<>();
                while (result.next()) ids.add(result.getLong("thread_id"));
                return ids;
            }
        }
    }

    private ConversationInfo mapThread(ResultSet result, boolean hasPreview) throws SQLException {
        String preview = hasPreview ? result.getString("content") : null;
        var sentAt = hasPreview ? result.getTimestamp("sent_at") : null;
        var thread = new ConversationInfo(result.getLong("thread_id"), result.getTimestamp("created_at").toInstant(),
                result.getString("display_name"), result.getString("description"), preview == null ? "" : preview,
                sentAt == null ? null : sentAt.toInstant(), result.getLong("entity_id"),
                result.getLong("requester_id"), result.getString("requester_name"),
                result.getObject("assigned_responder_id", Long.class), result.getLong("queue_order"),
                result.getString("status"));
        if (hasPreview) thread.setReadThroughSequence(result.getLong("read_through_seq"));
        return thread;
    }
}
