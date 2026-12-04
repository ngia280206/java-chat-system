package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.KeyEnvelope;

public class GroupKeyRepository {
    private final ConnectionFactory factory;

    public GroupKeyRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public int findCurrentVersion(long groupId) throws SQLException {
        try (var connection = factory.getConnection()) {
            return findCurrentVersion(connection, groupId);
        }
    }

    private int findCurrentVersion(Connection connection, long groupId) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT key_version FROM chat.group_key_versions
                WHERE conversation_id = ? AND retired_at IS NULL
                """)) {
            statement.setLong(1, groupId);
            try (var result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    // The caller owns this transaction and must roll it back if any step fails.
    public void saveVersion(Connection tx, long actorId, long groupId, int expectedVersion,
                            List<KeyEnvelope> envelopes) throws SQLException {
        if (tx.getAutoCommit()) throw new IllegalArgumentException("A transaction is required.");
        try (var statement = tx.prepareStatement("SELECT chat.require_group_admin(?, ?)")) {
            statement.setLong(1, actorId);
            statement.setLong(2, groupId);
            statement.execute();
        }
        try (var statement = tx.prepareStatement(
                "SELECT encryption_mode FROM chat.conversations WHERE conversation_id = ?")) {
            statement.setLong(1, groupId);
            try (var result = statement.executeQuery()) {
                if (!result.next() || !"E2EE".equals(result.getString(1))) {
                    throw new SQLException("An encrypted group is required.", "23514");
                }
            }
        }
        if (expectedVersion < 0 || expectedVersion == Integer.MAX_VALUE
                || findCurrentVersion(tx, groupId) != expectedVersion) {
            throw new SQLException("Group key version has changed. Reload the group.", "23505");
        }

        // Device registration locks these same users before inserting a device.
        try (var statement = tx.prepareStatement("""
                SELECT u.user_id FROM chat.users u
                JOIN chat.conversation_members cm ON cm.user_id = u.user_id
                WHERE cm.conversation_id = ? AND cm.left_at IS NULL
                ORDER BY u.user_id FOR SHARE OF u
                """)) {
            statement.setLong(1, groupId);
            try (var result = statement.executeQuery()) { while (result.next()) { } }
        }
        Set<Long> required = new HashSet<>();
        try (var statement = tx.prepareStatement("""
                SELECT cm.user_id, u.status, d.device_id
                FROM chat.conversation_members cm JOIN chat.users u ON u.user_id = cm.user_id
                LEFT JOIN chat.user_devices d ON d.user_id = cm.user_id AND d.revoked_at IS NULL
                WHERE cm.conversation_id = ? AND cm.left_at IS NULL
                ORDER BY cm.user_id, d.device_id
                """)) {
            statement.setLong(1, groupId);
            try (var result = statement.executeQuery()) {
                while (result.next()) {
                    long deviceId = result.getLong("device_id");
                    if (result.wasNull() || !"ACTIVE".equals(result.getString("status"))) {
                        throw new SQLException("Every member needs an active account and device.", "23514");
                    }
                    required.add(deviceId);
                }
            }
        }
        Set<Long> provided = new HashSet<>();
        if (envelopes == null) throw new IllegalArgumentException("Key envelopes are required.");
        for (KeyEnvelope envelope : envelopes) {
            if (envelope == null || envelope.getWrappedKey() == null || envelope.getWrappedKey().length == 0
                    || !provided.add(envelope.getDeviceId())) {
                throw new IllegalArgumentException("Each device needs one nonempty key envelope.");
            }
        }
        if (!provided.equals(required) || required.isEmpty()) {
            throw new SQLException("Key envelopes must match all current member devices.", "23514");
        }
        try (var statement = tx.prepareStatement("""
                UPDATE chat.group_key_versions SET retired_at = clock_timestamp()
                WHERE conversation_id = ? AND retired_at IS NULL
                """)) {
            statement.setLong(1, groupId);
            statement.executeUpdate();
        }
        int next = expectedVersion + 1;
        try (var statement = tx.prepareStatement("""
                INSERT INTO chat.group_key_versions(conversation_id, key_version, created_by) VALUES (?, ?, ?)
                """)) {
            statement.setLong(1, groupId);
            statement.setInt(2, next);
            statement.setLong(3, actorId);
            statement.executeUpdate();
        }
        try (var statement = tx.prepareStatement("""
                INSERT INTO chat.group_key_envelopes(conversation_id, key_version, device_id, wrapped_key)
                VALUES (?, ?, ?, ?)
                """)) {
            for (KeyEnvelope envelope : envelopes) {
                statement.setLong(1, groupId);
                statement.setInt(2, next);
                statement.setLong(3, envelope.getDeviceId());
                statement.setBytes(4, envelope.getWrappedKey());
                statement.executeUpdate();
            }
        }
    }

    public KeyEnvelope findForDevice(long actorId, long deviceId, long groupId, int version) throws SQLException {
        String sql = """
                SELECT e.wrapped_key FROM chat.group_key_envelopes e
                JOIN chat.user_devices d ON d.device_id = e.device_id
                JOIN chat.users u ON u.user_id = d.user_id
                JOIN chat.conversation_members cm ON cm.user_id = d.user_id AND cm.conversation_id = e.conversation_id
                WHERE e.conversation_id = ? AND e.key_version = ? AND e.device_id = ?
                    AND d.user_id = ? AND d.revoked_at IS NULL AND u.status = 'ACTIVE' AND cm.left_at IS NULL
                """;
        try (var connection = factory.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, groupId);
            statement.setInt(2, version);
            statement.setLong(3, deviceId);
            statement.setLong(4, actorId);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Key envelope is unavailable for this device.", "42501");
                return new KeyEnvelope(deviceId, result.getBytes("wrapped_key"));
            }
        }
    }
}
