package com.chatsystem.backend.service;

import com.chatsystem.backend.repository.*;
import com.chatsystem.backend.model.*;
import java.time.*;
import java.io.IOException;
import java.sql.SQLException;
import at.favre.lib.crypto.bcrypt.BCrypt;

class AccountServiceFixture {
    static final String PASSWORD = "DemoPass123!";
    private static final String HASH = BCrypt.withDefaults().hashToString(4, PASSWORD.toCharArray());
    UserAccount account = user(HASH, SystemRole.USER, UserStatus.ACTIVE);
    UserAccount user(String hash, SystemRole role, UserStatus status) {
        return new UserAccount(1, "test", "user@example.com", hash, "Test", null, null, null,
                role, status, Instant.EPOCH, null);
    }
    final UserRepository users = new UserRepository(null) {
        @Override public UserAccount findByEmail(String email) { return account.getEmail().equals(email) ? account : null; }
        @Override public UserAccount findById(long id) { return id == 1 ? account : null; }
        @Override public boolean updatePasswordHash(long id, String hash) {
            account = user(hash, account.getSystemRole(), account.getStatus()); return true;
        }
        @Override public boolean changePasswordHash(long id, String old, String next) {
            return account.getPassword_Hash().equals(old) && updatePasswordHash(id, next);
        }
        @Override public void resetPassword(long id, String hash, ResetDelivery send) throws IOException {
            send.send(); updatePasswordHash(id, hash);
        }
        @Override public UserAccount create(String name, String email, String hash, String fullName,
                LocalDate birth, String gender, String address, SystemRole role) throws SQLException {
            if (findByEmail(email) != null) throw new SQLException("Duplicate email", "23505");
            return new UserAccount(2, name, email, hash, fullName, birth, gender, address, role, UserStatus.ACTIVE, Instant.EPOCH, null);
        }
    };
}
