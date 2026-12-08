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
        StringBuilder name = new StringBuilder("user");
        for (int i = 0; i < 16; i++) name.append(secureRandom.nextInt(10));
        return name.toString();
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
        if (password == null || !password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        if (displayName == null || displayName.isEmpty() || displayName.length() > 150 || displayName.trim().length() != displayName.length()) {
            throw new IllegalArgumentException("Display name must be smaller than 150 characters and cannot have leading or trailing whitespace.");
        }
        validatePassword(password);
        if (email == null || email.isEmpty() || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") || email.length() > 254) {
            throw new IllegalArgumentException("Invalid email format.");
        }

        String passwordHash = BCrypt.withDefaults().hashToString(12, password.toCharArray());
        UserAccount user = createAccount(displayName, email.toLowerCase(java.util.Locale.ROOT), passwordHash);
        try {
            emailService.sendWelcomeEmail(user.getEmail(), user.getFullName());
        } catch (IOException e) {
            System.getLogger(AuthService.class.getName()).log(System.Logger.Level.WARNING, "Welcome email was not delivered");
        }
        return user;
    }
    private UserAccount createAccount(String name, String email, String hash) throws SQLException {
        for (int attempt = 1; ; attempt++) {
            try {
                return userRepository.create(generateUsername(), email, hash, name, null, null, null, SystemRole.USER);
            } catch (org.postgresql.util.PSQLException e) {
                var details = e.getServerErrorMessage();
                if (attempt >= 5 || !"23505".equals(e.getSQLState()) || details == null
                        || !"uq_users_username_ci".equals(details.getConstraint())) throw e;
            }
        }
    }

    public static final class AccountLockedException extends IllegalArgumentException {
        private AccountLockedException() {
            super("Your account is locked. Please contact an administrator for assistance.");
        }
    }

    public LoginResult login(String email, String password) throws SQLException {
        return login(email, password, false);
    }
    public LoginResult login(String email, String password, boolean adminRequired) throws SQLException {
        if (email == null || password == null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) throw new IllegalArgumentException("Invalid email or password.");
        UserAccount user = userRepository.findByEmail(email.strip().toLowerCase(java.util.Locale.ROOT));
        if (user == null || user.getStatus() == UserStatus.DELETED) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        BCrypt.Result result = BCrypt.verifyer().verify(password.toCharArray(), user.getPassword_Hash());
        if (!result.verified) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccountLockedException();
        }
        if (adminRequired && user.getSystemRole() != SystemRole.ADMIN) {
            throw new SecurityException("Administrator access is required.");
        }
        activityRepository.recordLogin(user.getId());
        String sessionToken = sessionService.createSessionToken(user.getId());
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
        validatePassword(newPassword);
        String newPasswordHash = BCrypt.withDefaults().hashToString(12, newPassword.toCharArray());
        if (!userRepository.changePasswordHash(user.getId(), user.getPassword_Hash(), newPasswordHash)) {
            throw new IllegalArgumentException("The credential changed. Sign in again.");
        }
    }
    static void validatePassword(String value) {
        if (value == null || value.length() < 8 || value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || !value.matches(".*[0-9].*") || !value.matches(".*[A-Z].*") || !value.matches(".*[a-z].*")
                || value.chars().noneMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))) {
            throw new IllegalArgumentException("Use at least 8 characters with uppercase, lowercase, a digit and a special character (maximum 72 UTF-8 bytes).");
        }
    }

    private String generateRandomPassword() {
        StringBuilder sb = new StringBuilder();
        String characters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*()-+";
        for (int i = 0; i < 12; i++) {
            sb.append(characters.charAt(secureRandom.nextInt(characters.length())));
        }
        return sb.toString();
    }
    public void requestPasswordReset(String email) throws SQLException, IOException {
        UserAccount user = userRepository.findByEmail(email.toLowerCase(java.util.Locale.ROOT));
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalArgumentException("No account found with the provided email.");
        }
        String generatedPassword = generateRandomPassword();
        String newPasswordHash = BCrypt.withDefaults().hashToString(12, generatedPassword.toCharArray());
        userRepository.resetPassword(user.getId(), newPasswordHash,
                () -> emailService.sendResetPassword(user.getEmail(), generatedPassword));
        sessionService.invalidateUserSessions(user.getId());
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
