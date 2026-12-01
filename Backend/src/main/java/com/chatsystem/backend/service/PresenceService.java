package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import com.chatsystem.backend.model.UserAccount;

public class PresenceService {
    private final SessionService sessions;
    private final Clock clock;
    private final Duration ttl;
    private final Map<String, Heartbeat> heartbeats = new ConcurrentHashMap<>();

    private static class Heartbeat {
        private final long userId;
        private final Instant lastSeen;

        private Heartbeat(long userId, Instant lastSeen) {
            this.userId = userId;
            this.lastSeen = lastSeen;
        }
    }

    public PresenceService(SessionService sessions, Clock clock, Duration ttl) {
        this.sessions = Objects.requireNonNull(sessions);
        this.clock = Objects.requireNonNull(clock);
        this.ttl = Objects.requireNonNull(ttl);
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("Heartbeat TTL must be positive.");
        }
    }

    public void heartbeat(String token) throws SQLException {
        UserAccount user = sessions.requireUser(token);
        if (user == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        heartbeats.put(token, new Heartbeat(user.getId(), clock.instant()));
    }

    public void markOffline(String token) {
        if (token != null) {
            heartbeats.remove(token);
        }
    }

    public boolean isOnline(long userId) throws SQLException {
        Instant now = clock.instant();
        boolean online = false;
        for (var entry : heartbeats.entrySet()) {
            String token = entry.getKey();
            Heartbeat heartbeat = entry.getValue();
            if (!heartbeat.lastSeen.plus(ttl).isAfter(now)) {
                heartbeats.remove(token, heartbeat);
                continue;
            }
            if (heartbeat.userId != userId) {
                continue;
            }

            UserAccount user = sessions.requireUser(token);
            if (user == null) {
                // Remove the entry checked here, preserving any newer heartbeat.
                heartbeats.remove(token, heartbeat);
            } else {
                online = true;
            }
        }
        return online;
    }
}
