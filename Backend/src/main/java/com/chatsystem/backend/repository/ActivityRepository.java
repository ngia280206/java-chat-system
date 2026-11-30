package com.chatsystem.backend.repository;

import java.sql.SQLException;

import com.chatsystem.backend.database.ConnectionFactory;

public class ActivityRepository {
    private ConnectionFactory factory;

    public ActivityRepository(ConnectionFactory factory) {
        this.factory = factory;
    }
    public void recordLogin(long userId) throws SQLException {
        try (var connection = factory.getConnection()) {
            var statement = connection.prepareStatement("INSERT INTO chat.login_history (user_id, logged_in_at) VALUES (?, NOW())");
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }
    public void recordAppOpen(long userId) throws SQLException {
        try (var connection = factory.getConnection()) {
            var statement = connection.prepareStatement("INSERT INTO chat.activity_logs (user_id, event_type) VALUES (?, 'APP_OPEN')");
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }
}
