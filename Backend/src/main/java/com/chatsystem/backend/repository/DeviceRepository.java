package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.DeviceInfo;

public class DeviceRepository {
    private final ConnectionFactory factory;

    public DeviceRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public long registerOrFind(long actorId, byte[] publicKey) throws SQLException {
        if (publicKey == null || publicKey.length == 0) {
            throw new IllegalArgumentException("Public key is required.");
        }
        try (var connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                // Serialize registrations for this account to avoid duplicate devices.
                try (var statement = connection.prepareStatement(
                        "SELECT user_id FROM chat.users WHERE user_id = ? AND status = 'ACTIVE' FOR UPDATE")) {
                    statement.setLong(1, actorId);
                    try (var result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Active account is required.", "42501");
                    }
                }
                Long deviceId = null;
                try (var statement = connection.prepareStatement("""
                        SELECT device_id, revoked_at FROM chat.user_devices
                        WHERE user_id = ? AND public_key = ? ORDER BY device_id
                        """)) {
                    statement.setLong(1, actorId);
                    statement.setBytes(2, publicKey);
                    try (var result = statement.executeQuery()) {
                        while (result.next()) {
                            if (result.getTimestamp("revoked_at") != null) {
                                throw new SQLException("This device key has been revoked.", "42501");
                            }
                            deviceId = result.getLong("device_id");
                        }
                    }
                }
                if (deviceId == null) {
                    try (var statement = connection.prepareStatement("""
                            INSERT INTO chat.user_devices(user_id, public_key) VALUES (?, ?)
                            RETURNING device_id
                            """)) {
                        statement.setLong(1, actorId);
                        statement.setBytes(2, publicKey);
                        try (var result = statement.executeQuery()) {
                            if (!result.next()) throw new SQLException("Device could not be registered.");
                            deviceId = result.getLong(1);
                        }
                    }
                }
                connection.commit();
                return deviceId;
            } catch (SQLException | RuntimeException failure) {
                try { connection.rollback(); }
                catch (SQLException rollbackFailure) { failure.addSuppressed(rollbackFailure); }
                throw failure;
            }
        }
    }

    public List<DeviceInfo> findActiveDevices(List<Long> userIds) throws SQLException {
        if (userIds == null || userIds.isEmpty()) return List.of();
        try (Connection connection = factory.getConnection()) {
            var ids = connection.createArrayOf("bigint", userIds.toArray(new Long[0]));
            try (var statement = connection.prepareStatement("""
                    SELECT d.device_id, d.user_id, d.public_key
                    FROM chat.user_devices d JOIN chat.users u ON u.user_id = d.user_id
                    WHERE d.user_id = ANY (?) AND d.revoked_at IS NULL AND u.status = 'ACTIVE'
                    ORDER BY d.user_id, d.device_id
                    """)) {
                statement.setArray(1, ids);
                try (var result = statement.executeQuery()) {
                    List<DeviceInfo> devices = new ArrayList<>();
                    while (result.next()) {
                        devices.add(new DeviceInfo(result.getLong("device_id"), result.getLong("user_id"),
                                result.getBytes("public_key")));
                    }
                    return devices;
                }
            } finally {
                ids.free();
            }
        }
    }
}
