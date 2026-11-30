package com.chatsystem.backend.repository;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UserRepositoryIntegrationTest extends PostgresRepositoryFixture {
    @Test void lookupAndProfileUpdatesRoundTrip() throws Exception {
        assertEquals(account.getId(), users.findByEmail(account.getEmail().toUpperCase(java.util.Locale.ROOT)).getId());
        assertNull(users.findByEmail("missing-" + account.getEmail()));
        var birth = java.time.LocalDate.of(2000, 3, 14);
        assertTrue(users.updateProfile(account.getId(), "Updated", birth, "Other", "District 3"));
        var stored = users.findById(account.getId());
        assertEquals("Updated", stored.getFullName());
        assertEquals(birth, stored.getDateOfBirth());
        assertEquals("District 3", stored.getAddress());
    }

    @Test void passwordHashIsPersisted() throws Exception {
        assertTrue(users.updatePasswordHash(account.getId(), "integration-test-hash-2"));
        assertEquals("integration-test-hash-2", users.findById(account.getId()).getPassword_Hash());
    }
}
