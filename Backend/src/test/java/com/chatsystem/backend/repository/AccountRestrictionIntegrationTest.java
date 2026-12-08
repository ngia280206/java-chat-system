package com.chatsystem.backend.repository;

import org.junit.jupiter.api.Test;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

class AccountRestrictionIntegrationTest extends SocialChatRepositoryFixture {
    @Test void directDecisionRequiresReasonPersistsAuditAndDoesNotInventReport() throws Exception {
        try (var statement = tx.prepareStatement("UPDATE chat.users SET system_role='ADMIN' WHERE user_id=?")) {
            statement.setLong(1, first); statement.executeUpdate();
        }
        var admin = new AdminRepository(repositoryFactory);
        for (String reason : new String[]{null, "", " ", "\t\n"}) {
            assertEquals("23514", sqlFailure(() -> admin.setLocked(first, second, true, reason)).getSQLState());
        }
        assertEquals("23514", sqlFailure(() -> admin.setLocked(first, second, true)).getSQLState());
        admin.setLocked(first, second, true, "Repeated abuse");
        try (var statement = tx.prepareStatement("SELECT admin_id,reason,created_at FROM chat.account_restriction_actions WHERE target_id=?")) {
            statement.setLong(1, second);
            try (var result = statement.executeQuery()) {
                assertTrue(result.next()); assertEquals(first,result.getLong("admin_id"));
                assertEquals("Repeated abuse",result.getString("reason")); assertNotNull(result.getTimestamp("created_at"));
                assertFalse(result.next());
            }
        }
        try (var statement = tx.prepareStatement("SELECT count(*) FROM chat.spam_reports WHERE reported_user_id=?")) {
            statement.setLong(1, second); try (var result=statement.executeQuery()) { result.next(); assertEquals(0,result.getInt(1)); }
        }
        assertEquals(com.chatsystem.backend.model.UserStatus.LOCKED, users.findById(second).getStatus());
        admin.setLocked(first, second, false);
        assertEquals(com.chatsystem.backend.model.UserStatus.ACTIVE, users.findById(second).getStatus());
    }

    @Test void restrictedRecipientRejectsInsertAndUnlockAllowsDelivery() throws Exception {
        long conversationId=id(conversations.createDirect(first,second).toMap());
        try(var statement=tx.prepareStatement("UPDATE chat.users SET status='LOCKED' WHERE user_id=?")) {
            statement.setLong(1,second); statement.executeUpdate();
        }
        assertEquals("P2104",sqlFailure(()->messages.send(first,conversationId,"denied")).getSQLState());
        assertTrue(messages.findHistory(first,conversationId,50,null).isEmpty());
        try(var statement=tx.prepareStatement("UPDATE chat.users SET status='ACTIVE' WHERE user_id=?")) {
            statement.setLong(1,second); statement.executeUpdate();
        }
        assertNotNull(messages.send(first,conversationId,"allowed"));
    }
}
