package com.chatsystem.backend.service;

import com.chatsystem.backend.model.*;
import com.chatsystem.backend.repository.ActivityRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.*;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest extends AccountServiceFixture {
    final SessionService sessions = new SessionService(users);
    int logins;
    String deliveredPassword;
    boolean mailFails;
    AuthService auth;

    @BeforeEach void setup(@TempDir Path directory) throws Exception {
        EmailService mail = new EmailService(Files.createFile(directory.resolve("mail.properties")).toString()) {
            @Override public void sendWelcomeEmail(String email, String name) {}
            @Override public void sendResetPassword(String email, String password) throws IOException {
                if (mailFails) throw new IOException("Mail unavailable");
                deliveredPassword = password;
            }
        };
        auth = new AuthService(users, sessions, new ActivityRepository(null) {
            @Override public void recordLogin(long id) { logins++; }
        }, mail);
    }

    @Test void onlySuccessfulLoginsCreateHistory() throws Exception {
        var login = auth.login(account.getEmail(), PASSWORD);
        assertSame(account, sessions.requireUser(login.getToken()));
        assertThrows(IllegalArgumentException.class, () -> auth.login(account.getEmail(), "wrong"));
        account = user(account.getPassword_Hash(), SystemRole.USER, UserStatus.LOCKED);
        assertThrows(IllegalArgumentException.class, () -> auth.login(account.getEmail(), PASSWORD));
        assertEquals(1, logins);
    }

    @Test void lockedNoticeRequiresCorrectPasswordAndUnlockRestoresLogin() throws Exception {
        account = user(account.getPassword_Hash(), SystemRole.USER, UserStatus.LOCKED);
        assertEquals("Invalid email or password.", assertThrows(IllegalArgumentException.class,
                () -> auth.login(account.getEmail(), "wrong")).getMessage());
        assertEquals("Your account is locked. Please contact an administrator for assistance.",
                assertThrows(IllegalArgumentException.class, () -> auth.login(account.getEmail(), PASSWORD)).getMessage());
        assertEquals(0, logins);
        account = user(account.getPassword_Hash(), SystemRole.USER, UserStatus.ACTIVE);
        assertNotNull(auth.login(account.getEmail(), PASSWORD).getToken());
    }

    @Test void registrationHashesPasswordAndRejectsDuplicateEmail() throws Exception {
        var created = auth.register("New", "new@example.com", PASSWORD, PASSWORD, true);
        assertEquals(SystemRole.USER, created.getSystemRole());
        assertNotEquals(PASSWORD, created.getPassword_Hash());
        assertThrows(SQLException.class, () -> auth.register("Test", account.getEmail(), PASSWORD, PASSWORD, true));
    }

    @Test void passwordChangeRequiresValidSessionAndCurrentPassword() throws Exception {
        String token = auth.login(account.getEmail(), PASSWORD).getToken();
        assertThrows(IllegalArgumentException.class, () -> auth.changePassword(token, "wrong", "OtherPass123!"));
        auth.changePassword(token, PASSWORD, "OtherPass123!");
        assertThrows(IllegalArgumentException.class, () -> auth.login(account.getEmail(), PASSWORD));
        auth.login(account.getEmail(), "OtherPass123!");
        auth.logout(token);
        assertThrows(IllegalArgumentException.class, () -> auth.changePassword(token, "OtherPass123!", PASSWORD));
    }

    @Test void resetChangesCredentialAndRevokesSessionsOnlyAfterDelivery() throws Exception {
        String token = auth.login(account.getEmail(), PASSWORD).getToken();
        mailFails = true;
        assertThrows(IOException.class, () -> auth.requestPasswordReset(account.getEmail()));
        auth.login(account.getEmail(), PASSWORD);
        assertNotNull(sessions.requireUser(token));
        mailFails = false;
        auth.requestPasswordReset(account.getEmail());
        assertNull(sessions.requireUser(token));
        auth.login(account.getEmail(), deliveredPassword);
    }
}
