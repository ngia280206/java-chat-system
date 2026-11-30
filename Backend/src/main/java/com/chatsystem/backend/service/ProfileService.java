package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.time.LocalDate;

import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.UserRepository;

public class ProfileService {
    private final UserRepository userRepository;
    private final SessionService sessionService;

    public ProfileService(UserRepository userRepository, SessionService sessionService) {
        this.userRepository = userRepository;
        this.sessionService = sessionService;
    }
    public UserAccount updateProfile(String token, String fullName, LocalDate dateOfBirth, String gender, String address) throws SQLException {
        UserAccount userAccount = sessionService.requireUser(token);
        if (userAccount == null) {
            throw new IllegalArgumentException("Invalid session token");
        }
        if (fullName == null || fullName.trim().isEmpty() || fullName.length() > 150) {
            throw new IllegalArgumentException("Full name cannot be empty");
        }
        if (gender != null && !gender.isEmpty() && !gender.equals("Male") && !gender.equals("Female") && !gender.equals("Other")) {
            throw new IllegalArgumentException("Gender must be 'Male', 'Female', or 'Other'");
        }
        if (address != null && address.length() > 255) {
            throw new IllegalArgumentException("Address cannot exceed 255 characters");
        }
        boolean success = userRepository.updateProfile(userAccount.getId(), fullName, dateOfBirth, gender, address);
        if (!success) {
            throw new SQLException("Failed to update profile");
        }
        return userRepository.findById(userAccount.getId());
    }
}
