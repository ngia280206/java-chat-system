package com.chatsystem.backend.repository;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ActivityRepositoryIntegrationTest extends PostgresRepositoryFixture {
    @Test void loginAndAppOpenHaveSeparateTimestampedRows() throws Exception {
        String logins = "SELECT count(logged_in_at) FROM chat.login_history WHERE user_id=?";
        String opens = "SELECT count(occurred_at) FROM chat.activity_logs WHERE user_id=? AND event_type='APP_OPEN'";
        assertEquals(0, count(logins));
        assertEquals(0, count(opens));
        activity.recordLogin(account.getId());
        assertEquals(1, count(logins));
        assertEquals(0, count(opens));
        activity.recordAppOpen(account.getId());
        assertEquals(1, count(opens));
        assertEquals(1, count(logins));
    }

    private int count(String query) throws Exception {
        try (var statement = tx.prepareStatement(query)) {
            statement.setLong(1, account.getId());
            try (var result = statement.executeQuery()) { result.next(); return result.getInt(1); }
        }
    }
}
