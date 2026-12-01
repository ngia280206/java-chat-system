package com.chatsystem.backend.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import com.chatsystem.backend.model.SystemRole;
import com.chatsystem.backend.model.UserStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PresenceServiceTest extends AccountServiceFixture {
    private Instant now = Instant.EPOCH;
    private final Clock clock = new Clock() {
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        public Instant instant() { return now; }
    };
    private final SessionService sessions = new SessionService(users, clock);
    private final PresenceService presence = new PresenceService(sessions, clock, Duration.ofSeconds(30));

    @Test void heartbeatExpiresAtTtlAndCanBeRenewed() throws Exception {
        String token = sessions.createSessionToken(1);
        assertFalse(presence.isOnline(1));
        presence.heartbeat(token);
        now = now.plusSeconds(29);
        assertTrue(presence.isOnline(1));
        now = now.plusSeconds(1);
        assertFalse(presence.isOnline(1));
        presence.heartbeat(token);
        assertTrue(presence.isOnline(1));
        assertFalse(presence.isOnline(2));
    }

    @Test void remainingSessionKeepsAccountOnline() throws Exception {
        String first = sessions.createSessionToken(1);
        String second = sessions.createSessionToken(1);
        presence.heartbeat(first);
        presence.heartbeat(second);
        presence.markOffline(first);
        assertTrue(presence.isOnline(1));
        sessions.invalidateSession(second);
        assertFalse(presence.isOnline(1));
        presence.markOffline(null);
    }

    @Test void invalidExpiredAndLockedSessionsCannotStayOnline() throws Exception {
        assertThrows(SecurityException.class, () -> presence.heartbeat("invalid"));
        assertThrows(SecurityException.class, () -> presence.heartbeat(null));
        String token = sessions.createSessionToken(1);
        now = now.plusSeconds(3590);
        presence.heartbeat(token);
        now = now.plusSeconds(10);
        assertFalse(presence.isOnline(1));
        assertThrows(SecurityException.class, () -> presence.heartbeat(token));
        String next = sessions.createSessionToken(1);
        presence.heartbeat(next);
        account = user("hash", SystemRole.USER, UserStatus.LOCKED);
        assertFalse(presence.isOnline(1));
        assertThrows(SecurityException.class, () -> presence.heartbeat(next));
    }

    @Test void ttlMustBePositive() {
        assertThrows(IllegalArgumentException.class,
                () -> new PresenceService(sessions, clock, Duration.ZERO));
    }
}
