package com.chatsystem.backend.service;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.UserRepository;

public class SessionService {
    private final java.time.Clock clock;
    private final UserRepository userRepository;
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    private class Session {
        private long userId;
        private Instant expiresAt;
        public Session(long userId, Instant expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }
    }

    private String generateSessionToken() {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }
    public SessionService(UserRepository userRepository) {
        this(userRepository, java.time.Clock.systemUTC());
    }
    SessionService(UserRepository userRepository, java.time.Clock clock) {
        this.clock = clock;
        this.userRepository = userRepository;
    }
    public String createSessionToken(long userId) {
        String sessionToken = generateSessionToken();
        Instant expiresAt = clock.instant().plusSeconds(3600); // 1 hour expiration
        sessions.put(sessionToken, new Session(userId, expiresAt));
        return sessionToken;
    }
    public UserAccount requireUser(String sessionToken) throws SQLException {
        if (sessionToken == null || sessionToken.isEmpty()) {
            return null;
        }
        Session session = sessions.get(sessionToken);
        if (session == null || !session.expiresAt.isAfter(clock.instant())) {
            sessions.remove(sessionToken);
            return null;
        }
        UserAccount user = userRepository.findById(session.userId);
        if (user == null || user.getStatus() != com.chatsystem.backend.model.UserStatus.ACTIVE) {
            sessions.remove(sessionToken);
            return null;
        }
        return user;
    }
    public UserAccount requireAdmin(String sessionToken) throws SQLException {
        UserAccount user = requireUser(sessionToken);
        if (user == null || user.getSystemRole() != com.chatsystem.backend.model.SystemRole.ADMIN) {
            return null;
        }
        return user;
    }
    public void invalidateSession(String sessionToken) {
        if (sessionToken == null || sessionToken.isEmpty()) {
            return;
        }
        sessions.remove(sessionToken);
    }
    public void invalidateUserSessions(long userId) {
        if (userId <= 0) {
            return;
        }
        sessions.entrySet().removeIf(entry -> entry.getValue().userId == userId);
    }
}
