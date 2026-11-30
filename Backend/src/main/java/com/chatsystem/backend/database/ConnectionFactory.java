package com.chatsystem.backend.database;

import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import com.chatsystem.backend.config.DatabaseConfig;

public class ConnectionFactory {
    private DatabaseConfig config = new DatabaseConfig();

    public ConnectionFactory(String configFilePath) throws IOException {
        config.load(configFilePath);
    }
    public Connection getConnection() throws SQLException {
        String dburl = config.getProperty("db.url");
        String user = config.getProperty("db.username");
        String password = config.getProperty("db.password");
        return DriverManager.getConnection(dburl, user, password);
    }
}
