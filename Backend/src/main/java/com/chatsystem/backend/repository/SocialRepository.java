package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.FriendRequestInfo;
import com.chatsystem.backend.model.UserInfo;

public class SocialRepository {
    private final ConnectionFactory factory;

    public SocialRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    private UserInfo mapUserRow(ResultSet result) throws SQLException {
        long id = result.getLong("user_id");
        String username = result.getString("username");
        String email = result.getString("email");
        String fullName = result.getString("full_name");
        String role = result.getString("system_role");
        String status = result.getString("status");
        Instant createdAt = result.getTimestamp("created_at").toInstant();
        return new UserInfo(id, username, email, fullName, role, status, createdAt);
    }

    public List<UserInfo> findFriends(long actorId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.username, u.email, u.full_name,
                       u.system_role, u.status, u.created_at
                FROM chat.users u
                JOIN chat.friendships f
                    ON u.user_id = f.user_id_1 OR u.user_id = f.user_id_2
                WHERE (f.user_id_1 = ? OR f.user_id_2 = ?)
                    AND u.user_id <> ?
                ORDER BY u.full_name, u.user_id
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, actorId);
            statement.setLong(3, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> friends = new ArrayList<>();
                while (result.next()) {
                    friends.add(mapUserRow(result));
                }
                return friends;
            }
        }
    }

    public List<UserInfo> findDiscoverableUsers(long actorId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.username, u.email, u.full_name,
                       u.system_role, u.status, u.created_at
                FROM chat.users u
                WHERE u.user_id <> ?
                    AND u.status = 'ACTIVE'
                    AND NOT EXISTS (
                        SELECT 1
                        FROM chat.user_blocks b
                        WHERE (b.blocker_id = ? AND b.blocked_id = u.user_id)
                            OR (b.blocker_id = u.user_id AND b.blocked_id = ?)
                    )
                ORDER BY u.full_name, u.user_id
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, actorId);
            statement.setLong(3, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> discoverableUsers = new ArrayList<>();
                while (result.next()) {
                    discoverableUsers.add(mapUserRow(result));
                }
                return discoverableUsers;
            }
        }
    }

    public List<UserInfo> findBlockedUsers(long actorId) throws SQLException {
        String sql = """
                SELECT u.user_id, u.username, u.email, u.full_name,
                       u.system_role, u.status, u.created_at
                FROM chat.users u
                JOIN chat.user_blocks b ON u.user_id = b.blocked_id
                WHERE b.blocker_id = ?
                ORDER BY u.full_name, u.user_id
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> blockedUsers = new ArrayList<>();
                while (result.next()) {
                    blockedUsers.add(mapUserRow(result));
                }
                return blockedUsers;
            }
        }
    }

    public List<UserInfo> findRequestParticipants(long actorId) throws SQLException {
        String sql = """
                SELECT DISTINCT u.user_id, u.username, u.email, u.full_name,
                                u.system_role, u.status, u.created_at
                FROM chat.users u
                JOIN chat.friend_requests fr
                    ON u.user_id = fr.sender_id OR u.user_id = fr.receiver_id
                WHERE (fr.sender_id = ? OR fr.receiver_id = ?)
                    AND u.user_id <> ?
                ORDER BY u.full_name, u.user_id
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, actorId);
            statement.setLong(3, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> participants = new ArrayList<>();
                while (result.next()) {
                    participants.add(mapUserRow(result));
                }
                return participants;
            }
        }
    }
    private FriendRequestInfo mapFriendRequestRow(ResultSet result) throws SQLException {
        long id = result.getLong("request_id");
        long senderId = result.getLong("sender_id");
        long receiverId = result.getLong("receiver_id");
        String status = result.getString("status");
        Instant createdAt = result.getTimestamp("created_at").toInstant();
        Timestamp responseTimestamp = result.getTimestamp("responded_at");
        Instant respondedAt = null;
        if (responseTimestamp != null) {
            respondedAt = responseTimestamp.toInstant();
        }
        return new FriendRequestInfo(id, senderId, receiverId, status, createdAt, respondedAt);
    }
    public List<FriendRequestInfo> findIncomingRequests(long actorId) throws SQLException {
        String sql = """
                SELECT fr.request_id, fr.sender_id, fr.receiver_id,
                       fr.status, fr.created_at, fr.responded_at
                FROM chat.friend_requests fr
                WHERE fr.receiver_id = ? and fr.status = 'PENDING'
                ORDER BY fr.created_at DESC, fr.request_id DESC
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<FriendRequestInfo> incomingRequests = new ArrayList<>();
                while (result.next()) {
                    incomingRequests.add(mapFriendRequestRow(result));
                }
                return incomingRequests;
            }
        }
    }
    public List<FriendRequestInfo> findOutgoingRequests(long actorId) throws SQLException {
        String sql = """
                SELECT fr.request_id, fr.sender_id, fr.receiver_id,
                       fr.status, fr.created_at, fr.responded_at
                FROM chat.friend_requests fr
                WHERE fr.sender_id = ? and fr.status = 'PENDING'
                ORDER BY fr.created_at DESC, fr.request_id DESC
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            try (ResultSet result = statement.executeQuery()) {
                List<FriendRequestInfo> outgoingRequests = new ArrayList<>();
                while (result.next()) {
                    outgoingRequests.add(mapFriendRequestRow(result));
                }
                return outgoingRequests;
            }
        }
    }
    public FriendRequestInfo sendRequest(long actorId, long targetId) throws SQLException {
        String sql = """
                INSERT INTO chat.friend_requests (sender_id, receiver_id)
                VALUES (?, ?)
                RETURNING request_id, sender_id, receiver_id, status, created_at, responded_at
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, targetId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapFriendRequestRow(result);
                } else {
                    throw new SQLException("Failed to send friend request.");
                }
            }
        }
    }
    public FriendRequestInfo respondRequest(long actorId, long requestId, String status) throws SQLException {
        String respondSql = """
                SELECT chat.respond_friend_request(?, ?, CAST(? AS chat.friend_request_status))
                """;
        String findSql = """
                SELECT request_id, sender_id, receiver_id, status, created_at, responded_at
                FROM chat.friend_requests
                WHERE request_id = ?
                """;
        try (Connection connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(respondSql)) {
                    statement.setLong(1, actorId);
                    statement.setLong(2, requestId);
                    statement.setString(3, status);
                    statement.execute();
                }

                FriendRequestInfo request;
                try (PreparedStatement statement = connection.prepareStatement(findSql)) {
                    statement.setLong(1, requestId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new SQLException("Friend request not found after responding.");
                        }
                        request = mapFriendRequestRow(result);
                    }
                }
                connection.commit();
                return request;
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public boolean removeFriend(long actorId, long targetId) throws SQLException {
        String lockSql = "SELECT chat.lock_user_pair(?, ?)";
        String sql = """
                DELETE FROM chat.friendships
                WHERE user_id_1 = LEAST(?, ?)
                    AND user_id_2 = GREATEST(?, ?)
                """;
        try (Connection connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(lockSql)) {
                    statement.setLong(1, actorId);
                    statement.setLong(2, targetId);
                    statement.execute();
                }
                int affectedRows;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, actorId);
                    statement.setLong(2, targetId);
                    statement.setLong(3, actorId);
                    statement.setLong(4, targetId);
                    affectedRows = statement.executeUpdate();
                }
                connection.commit();
                return affectedRows > 0;
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public void blockUser(long actorId, long targetId) throws SQLException {
        String sql = "SELECT chat.block_user(?, ?)";
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, targetId);
            statement.execute();
        }
    }

    public void unblockUser(long actorId, long targetId) throws SQLException {
        String sql = "SELECT chat.unblock_user(?, ?)";
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            statement.setLong(2, targetId);
            statement.execute();
        }
    }

    private void rollbackAfterFailure(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
