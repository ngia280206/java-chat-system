package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.*;
import org.junit.jupiter.api.*;
import java.lang.reflect.*;
import java.sql.*;
import java.util.UUID;

abstract class PostgresRepositoryFixture {
    Connection tx;
    UserRepository users;
    ActivityRepository activity;
    UserAccount account;

    @BeforeEach void openTransaction() throws Exception {
        String config = System.getenv("CHAT_TEST_DB_CONFIG");
        Assumptions.assumeTrue(config != null && !config.isBlank(), "Set CHAT_TEST_DB_CONFIG to run PostgreSQL tests");
        tx = new ConnectionFactory(config).getConnection();
        tx.setAutoCommit(false);
        // Repositories own their connections. Lend them a view of the test transaction.
        Connection view = (Connection) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
            if (method.getName().equals("close")) return null;
            try { return method.invoke(tx, args); }
            catch (InvocationTargetException e) { throw e.getCause(); }
        });
        ConnectionFactory factory = new ConnectionFactory(config) {
            @Override public Connection getConnection() { return view; }
        };
        users = new UserRepository(factory);
        activity = new ActivityRepository(factory);
        String name = "test_" + UUID.randomUUID().toString().replace("-", "");
        account = users.create(name, name + "@example.com", "integration-test-hash-1",
                "Integration Test", null, null, null, SystemRole.USER);
    }

    @AfterEach void rollback() throws SQLException {
        if (tx != null) try (Connection ignored = tx) { tx.rollback(); }
    }
}
