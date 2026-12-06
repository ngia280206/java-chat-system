package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.SystemRole;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.model.UserStatus;

public class UserRepository {
    private ConnectionFactory connectionFactory;
    
    public UserRepository(ConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }
    private UserAccount mapRow(ResultSet resultSet) throws SQLException {
        return new UserAccount(
            resultSet.getLong("user_id"),
            resultSet.getString("username"),
            resultSet.getString("email"),
            resultSet.getString("password_hash"),
            resultSet.getString("full_name"),
            resultSet.getObject("date_of_birth", java.time.LocalDate.class),
                    resultSet.getString("gender"),
                    resultSet.getString("address"),
                    SystemRole.valueOf(resultSet.getString("system_role")),
                    UserStatus.valueOf(resultSet.getString("status")),
                    resultSet.getTimestamp("created_at").toInstant(),
                    resultSet.getTimestamp("deleted_at") != null ? resultSet.getTimestamp("deleted_at").toInstant() : null
                );
        }
        
    public UserAccount findById(long id) throws SQLException {
        try (Connection connection = connectionFactory.getConnection()) {
            PreparedStatement statement = connection.prepareStatement("SELECT * FROM chat.users WHERE user_id = ?");
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapRow(resultSet);
                }
                return null;
            }
        }
    }
    public UserAccount findByEmail(String email) throws SQLException {
        try (Connection connection = connectionFactory.getConnection()) {
            PreparedStatement statement = connection.prepareStatement("SELECT * FROM chat.users WHERE lower(email) = lower(?)");
            statement.setString(1, email);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapRow(resultSet);
                }
                return null;
            }
        }
    }
    public UserAccount create(String username, String email, String passwordHash, String fullName, java.time.LocalDate dateOfBirth, String gender, String address, SystemRole systemRole) throws SQLException {
        try (Connection connection = connectionFactory.getConnection()) {
            PreparedStatement statement = connection.prepareStatement("INSERT INTO chat.users (username, email, password_hash, full_name, date_of_birth, gender, address, system_role, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS chat.system_role), 'ACTIVE', NOW()) RETURNING *");
            statement.setString(1, username);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            statement.setString(4, fullName);
            statement.setObject(5, dateOfBirth, java.sql.Types.DATE);
            statement.setString(6, gender);
            statement.setString(7, address);
            statement.setString(8, systemRole.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapRow(resultSet);
                }
                return null;
            }
        }
    }
    public boolean updateProfile(long userId, String fullName, java.time.LocalDate dateOfBirth, String gender, String address) throws SQLException {
        try (Connection connection = connectionFactory.getConnection()) {
            PreparedStatement statement = connection.prepareStatement("UPDATE chat.users SET full_name = ?, date_of_birth = ?, gender = ?, address = ? WHERE user_id = ? AND status = 'ACTIVE'");
            statement.setString(1, fullName);
            statement.setObject(2, dateOfBirth, java.sql.Types.DATE);
            statement.setString(3, gender);
            statement.setString(4, address);
            statement.setLong(5, userId);
            int rowsAffected = statement.executeUpdate();
            return rowsAffected > 0;
        }
    }
    public boolean updatePasswordHash(long userId, String passwordHash) throws SQLException {
        try (Connection connection = connectionFactory.getConnection()) {
            PreparedStatement statement = connection.prepareStatement("UPDATE chat.users SET password_hash = ? WHERE user_id = ? AND status <> 'DELETED'");
            statement.setString(1, passwordHash);
            statement.setLong(2, userId);
            int rowsAffected = statement.executeUpdate();
            return rowsAffected > 0;
        }
    }

    public boolean changePasswordHash(long userId, String previousHash, String nextHash) throws SQLException {
        String sql = "UPDATE chat.users SET password_hash=? WHERE user_id=? AND password_hash=? AND status='ACTIVE'";
        try (var connection = connectionFactory.getConnection(); var update = connection.prepareStatement(sql)) {
            update.setString(1, nextHash);
            update.setLong(2, userId);
            update.setString(3, previousHash);
            return update.executeUpdate() == 1;
        }
    }

    @FunctionalInterface
    public interface ResetDelivery {
        void send() throws java.io.IOException;
    }

    /** The row lock serializes resets; a delivery error rolls back the new credential. */
    public void resetPassword(long userId, String hash, ResetDelivery delivery) throws SQLException, java.io.IOException {
        try (Connection connection = connectionFactory.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE chat.users SET password_hash = ? WHERE user_id = ? AND status = 'ACTIVE'")) {
                update.setString(1, hash);
                update.setLong(2, userId);
                if (update.executeUpdate() != 1) throw new SQLException("Account is unavailable");
                delivery.send();
                connection.commit();
            } catch (SQLException | java.io.IOException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }
}
