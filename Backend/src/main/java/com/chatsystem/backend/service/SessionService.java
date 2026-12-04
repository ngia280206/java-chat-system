package com.chatsystem.backend.service;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.UserRepository;
import com.chatsystem.backend.repository.DeviceRepository;

public class SessionService {
    private final java.time.Clock clock;
    private final UserRepository userRepository;
    private final DeviceRepository devices;
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    private class Session {
        private long userId;
        private Instant expiresAt;
        private volatile Long deviceId;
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
        this(userRepository, null, java.time.Clock.systemUTC());
    }
    public SessionService(UserRepository userRepository, DeviceRepository devices) {
        this(userRepository, devices, java.time.Clock.systemUTC());
    }
    SessionService(UserRepository userRepository, java.time.Clock clock) {
        this(userRepository, null, clock);
    }
    SessionService(UserRepository userRepository, DeviceRepository devices, java.time.Clock clock) {
        this.clock = clock;
        this.userRepository = userRepository;
        this.devices = devices;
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

    // Call only after verifying the private-key challenge for this token and device.
    public void bindVerifiedDevice(String token, long deviceId) throws SQLException {
        Session session = requireSession(token);
        if (deviceId <= 0) {
            throw new IllegalArgumentException("Invalid device ID.");
        }
        requireActiveDevice(session.userId, deviceId);
        session.deviceId = deviceId;
    }

    public long requireVerifiedDevice(String token) throws SQLException {
        Session session = requireSession(token);
        Long deviceId = session.deviceId;
        if (deviceId == null) {
            throw new SQLException("Verify a device for this session first.", "42501");
        }
        requireActiveDevice(session.userId, deviceId);
        return deviceId;
    }

    private Session requireSession(String token) throws SQLException {
        if (requireUser(token) == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        Session session = sessions.get(token);
        if (session == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        return session;
    }

    private void requireActiveDevice(long userId, long deviceId) throws SQLException {
        if (devices == null) {
            throw new IllegalStateException("Device repository is not configured.");
        }
        boolean owned = devices.findActiveDevices(List.of(userId)).stream()
                .anyMatch(device -> device.getDeviceId() == deviceId && device.getUserId() == userId);
        if (!owned) {
            throw new SQLException("Device is revoked or does not belong to this account.", "42501");
        }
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
