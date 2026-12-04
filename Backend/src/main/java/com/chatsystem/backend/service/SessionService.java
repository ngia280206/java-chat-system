package com.chatsystem.backend.service;

import java.security.SecureRandom;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.UserRepository;
import com.chatsystem.backend.repository.DeviceRepository;
import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;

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
        private DeviceChallenge challenge;
        public Session(long userId, Instant expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }
    }

    private static class DeviceChallenge {
        private final String id;
        private final byte[] publicKey;
        private final byte[] answer;
        private final Instant expiresAt;

        private DeviceChallenge(String id, byte[] publicKey, byte[] answer, Instant expiresAt) {
            this.id = id;
            this.publicKey = publicKey;
            this.answer = answer;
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

    public Map<String, Object> startDeviceVerification(String token, byte[] publicKey) throws SQLException {
        Session session = requireSession(token);
        if (devices == null) {
            throw new IllegalStateException("Device repository is not configured.");
        }
        if (publicKey == null || publicKey.length == 0 || publicKey.length > 2048) {
            throw new IllegalArgumentException("An X.509 RSA public key is required.");
        }
        try {
            RSAPublicKey key = (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(publicKey));
            if (key.getModulus().bitLength() < 2048 || key.getModulus().bitLength() > 8192) {
                throw new IllegalArgumentException("Device RSA key size must be between 2048 and 8192 bits.");
            }
            byte[] answer = new byte[32];
            secureRandom.nextBytes(answer);
            Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new OAEPParameterSpec(
                    "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT));
            byte[] encrypted = cipher.doFinal(answer);
            Instant expiresAt = clock.instant().plusSeconds(120);
            if (session.expiresAt.isBefore(expiresAt)) expiresAt = session.expiresAt;
            DeviceChallenge challenge = new DeviceChallenge(UUID.randomUUID().toString(), key.getEncoded(), answer, expiresAt);
            synchronized (session) {
                if (session.challenge != null) java.util.Arrays.fill(session.challenge.answer, (byte) 0);
                session.challenge = challenge;
            }
            return Map.of("challengeId", challenge.id,
                    "encryptedChallenge", Base64.getEncoder().encodeToString(encrypted),
                    "algorithm", "RSA-OAEP-256", "expiresAt", expiresAt.toString());
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Invalid RSA public key for device verification.");
        }
    }

    public long verifyDevice(String token, String challengeId, byte[] response) throws SQLException {
        Session session = requireSession(token);
        DeviceChallenge challenge;
        synchronized (session) {
            challenge = session.challenge;
            if (challenge == null || !challenge.id.equals(challengeId)) {
                throw new SQLException("Device challenge is unavailable for this session.", "42501");
            }
            session.challenge = null;
            boolean valid = challenge.expiresAt.isAfter(clock.instant()) && response != null
                    && MessageDigest.isEqual(challenge.answer, response);
            java.util.Arrays.fill(challenge.answer, (byte) 0);
            if (!valid) {
                throw new SQLException("Device challenge has expired or the response is incorrect.", "42501");
            }
        }
        // Persist only after proving possession of the private key.
        long deviceId = devices.registerOrFind(session.userId, challenge.publicKey);
        bindVerifiedDevice(token, deviceId);
        return deviceId;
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
