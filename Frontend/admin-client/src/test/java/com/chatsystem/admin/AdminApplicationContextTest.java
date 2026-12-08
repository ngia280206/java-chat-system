package com.chatsystem.admin;

import com.chatsystem.shared.model.status.UserStatus;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdminApplicationContextTest {
    @Test void contextsArePreauthenticatedAndIndependent() {
        var first = com.chatsystem.admin.TestContexts.create(); var second = com.chatsystem.admin.TestContexts.create();
        assertFalse(first.admin().getUsers().isEmpty());
        assertTrue(first.admin().lockUser(2, "Test restriction").isSuccess());
        assertEquals(UserStatus.LOCKED, first.admin().getUser(2).orElseThrow().getStatus());
        assertEquals(UserStatus.ACTIVE, second.admin().getUser(2).orElseThrow().getStatus());
        assertSame(first.store().getUsers(), first.admin().getUsers());
    }
}
