package com.chatsystem.backend.repository;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.UUID;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.SystemRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.assertThrows;

abstract class SocialChatRepositoryFixture extends PostgresRepositoryFixture {
    SocialRepository social;
    ConversationRepository conversations;
    MessageRepository messages;
    ConnectionFactory repositoryFactory;
    long first;
    long second;
    long outsider;

    @BeforeEach void prepareSocialChat() throws Exception {
        // Keep repository commits inside the outer test transaction while checking
        // deferred membership constraints at every successful repository commit.
        ConnectionFactory factory = new ConnectionFactory(System.getenv("CHAT_TEST_DB_CONFIG")) {
            @Override public Connection getConnection() throws SQLException {
                Savepoint boundary = tx.setSavepoint();
                return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class},
                        (proxy, method, args) -> {
                            switch (method.getName()) {
                                case "close":
                                case "setAutoCommit":
                                    return null;
                                case "commit":
                                    try (var statement = tx.createStatement()) {
                                        statement.execute("SET CONSTRAINTS ALL IMMEDIATE");
                                        statement.execute("SET CONSTRAINTS ALL DEFERRED");
                                    }
                                    return null;
                                case "rollback":
                                    if (args == null || args.length == 0) {
                                        tx.rollback(boundary);
                                        return null;
                                    }
                                    break;
                            }
                            try { return method.invoke(tx, args); }
                            catch (InvocationTargetException e) { throw e.getCause(); }
                        });
            }
        };
        social = new SocialRepository(factory);
        repositoryFactory = factory;
        conversations = new ConversationRepository(factory);
        messages = new MessageRepository(factory);
        first = account.getId();
        second = createUser();
        outsider = createUser();
    }

    private long createUser() throws SQLException {
        String name = "social_" + UUID.randomUUID().toString().replace("-", "");
        return users.create(name, name + "@example.com", "integration-test-hash-1", "Social Test",
                null, null, null, SystemRole.USER).getId();
    }

    SQLException sqlFailure(Executable action) throws SQLException {
        Savepoint boundary = tx.setSavepoint();
        try {
            return assertThrows(SQLException.class, action);
        } finally {
            tx.rollback(boundary);
        }
    }

    long id(java.util.Map<String, Object> data) {
        return ((Number) data.get("id")).longValue();
    }
}
