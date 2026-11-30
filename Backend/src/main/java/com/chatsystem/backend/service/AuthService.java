package com.chatsystem.backend.service;

import com.chatsystem.backend.repository.UserRepository;

import java.io.IOException;
import java.security.SecureRandom;
import java.sql.SQLException;

import com.chatsystem.backend.model.LoginResult;
import com.chatsystem.backend.model.SystemRole;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.model.UserInfo;
import com.chatsystem.backend.model.UserStatus;
import com.chatsystem.backend.repository.ActivityRepository;
import at.favre.lib.crypto.bcrypt.BCrypt;

public class AuthService {
    private final UserRepository userRepository;
    private final SessionService sessionService;
    private final ActivityRepository activityRepository;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();
    private String generateUsername() {
        byte[] randomBytes = new byte[16];
        secureRandom.nextBytes(randomBytes);
        StringBuilder usernameBuilder = new StringBuilder();
        for (byte b : randomBytes) {
            usernameBuilder.append(String.format("%02x", b));
        }
        return "user_" + usernameBuilder.toString();
    }
    public AuthService(UserRepository userRepository, SessionService sessionService, ActivityRepository activityRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.sessionService = sessionService;
        this.activityRepository = activityRepository;
        this.emailService = emailService;
    }
    public UserAccount register(String displayName, String email, String password, String confirmPassword, boolean termsAccepted) throws SQLException, IOException {
        if (!termsAccepted) {
            throw new IllegalArgumentException("Terms must be accepted.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        if (displayName == null || displayName.isEmpty() || displayName.length() > 150 || displayName.trim().length() != displayName.length()) {
            throw new IllegalArgumentException("Display name must be smaller than 150 characters and cannot have leading or trailing whitespace.");
        }
        if (password.length() < 8 || password.length() > 100 || !password.matches(".*[0-9].*") || !password.matches(".*[A-Z].*") || !password.matches(".*[a-z].*") || !password.matches(".*[^a-zA-Z0-9\\s].*")) {
            throw new IllegalArgumentException("Password must be between 8 and 100 characters and contain at least one digit, one uppercase letter, one lowercase letter and one special character.");
        }
        if (email == null || email.isEmpty() || !email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$") || email.length() > 254) {
            throw new IllegalArgumentException("Invalid email format.");
        }

        String passwordHash = BCrypt.withDefaults().hashToString(12, password.toCharArray());
        UserAccount user = userRepository.create(
        generateUsername(),
        email.toLowerCase(java.util.Locale.ROOT),
        passwordHash,
        displayName,
        null,
        null,
        null,
        SystemRole.USER
    );
        emailService.sendWelcomeEmail(user.getEmail(), user.getFullName());
        return user;
    }
    public LoginResult login(String email, String password) throws SQLException {
        UserAccount user = userRepository.findByEmail(email.toLowerCase(java.util.Locale.ROOT));
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        BCrypt.Result result = BCrypt.verifyer().verify(password.toCharArray(), user.getPassword_Hash());
        if (!result.verified) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        String sessionToken = sessionService.createSessionToken(user.getId());
        activityRepository.recordLogin(user.getId());
        return new LoginResult(UserInfo.from(user), sessionToken);
    }
    public void changePassword(String token, String currentPassword, String newPassword) throws SQLException {
        UserAccount user = sessionService.requireUser(token);
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalArgumentException("Invalid session token.");
        }
        BCrypt.Result result = BCrypt.verifyer().verify(currentPassword.toCharArray(), user.getPassword_Hash());
        if (!result.verified) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (newPassword.length() < 8 || newPassword.length() > 100 || !newPassword.matches(".*[0-9].*") || !newPassword.matches(".*[A-Z].*") || !newPassword.matches(".*[a-z].*") || !newPassword.matches(".*[^a-zA-Z0-9\\s].*")) {
            throw new IllegalArgumentException("New password must be between 8 and 100 characters and contain at least one digit, one uppercase letter, one lowercase letter and one special character.");
        }
        String newPasswordHash = BCrypt.withDefaults().hashToString(12, newPassword.toCharArray());
        userRepository.updatePasswordHash(user.getId(), newPasswordHash);
    }
    private String generateRandomPassword() {
        // TODO Auto-generated method stub
        StringBuilder sb = new StringBuilder();
        String characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*()-+";
        java.util.Random random = new java.util.Random();
        for (int i = 0; i < 12; i++) {
            sb.append(characters.charAt(random.nextInt(characters.length())));
        }
        return sb.toString();
    }
    public void requestPasswordReset(String email) throws SQLException, IOException {
        UserAccount user = userRepository.findByEmail(email.toLowerCase(java.util.Locale.ROOT));
        if (user == null) {
            throw new IllegalArgumentException("No account found with the provided email.");
        }
        String generatedPassword = generateRandomPassword();
        String newPasswordHash = BCrypt.withDefaults().hashToString(12, generatedPassword.toCharArray());
        userRepository.updatePasswordHash(user.getId(), newPasswordHash);
        emailService.sendResetPassword(user.getEmail(), generatedPassword);
    }
    public void logout(String token) {
        sessionService.invalidateSession(token);
    }
    public void recordAppOpen(String token) throws SQLException {
        UserAccount user = sessionService.requireUser(token);
        if (user == null) {
            throw new SecurityException("Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }
        activityRepository.recordAppOpen(user.getId());
    }

}
