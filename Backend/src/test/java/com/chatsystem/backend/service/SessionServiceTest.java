package com.chatsystem.backend.service;

import com.chatsystem.backend.model.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SessionServiceTest extends AccountServiceFixture {
    private Instant now = Instant.EPOCH;
    private final SessionService sessions = new SessionService(users, new Clock() {
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        public Instant instant() { return now; }
    });

    @Test void roleStatusAndExpirationAreRechecked() throws Exception {
        String token = sessions.createSessionToken(1);
        assertSame(account, sessions.requireUser(token));
        assertNull(sessions.requireAdmin(token));
        account = user("hash", SystemRole.ADMIN, UserStatus.ACTIVE);
        assertSame(account, sessions.requireAdmin(token));
        now = now.plusSeconds(3600);
        assertNull(sessions.requireUser(token));
        token = sessions.createSessionToken(1);
        account = user("hash", SystemRole.ADMIN, UserStatus.LOCKED);
        assertNull(sessions.requireAdmin(token));
    }

    @Test void individualAndAccountRevocation() throws Exception {
        String a = sessions.createSessionToken(1);
        String b = sessions.createSessionToken(1);
        assertNotEquals(a, b);
        sessions.invalidateSession(a);
        assertNull(sessions.requireUser(a));
        assertSame(account, sessions.requireUser(b));
        sessions.invalidateUserSessions(1);
        assertNull(sessions.requireUser(b));
    }
}
