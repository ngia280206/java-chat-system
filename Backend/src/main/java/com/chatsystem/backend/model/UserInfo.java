package com.chatsystem.backend.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class UserInfo {
    private long id;
    private String username;
    private String email;
    private String fullName;
    private String address;
    private LocalDate dateOfBirth;
    private String gender;
    private String role;
    private String status;
    private Instant createdAt;
    private Instant deletedAt;

    public UserInfo(long id, String username, String email, String fullName, String address, LocalDate dateOfBirth, String gender, String role, String status, Instant createdAt, Instant deletedAt) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.fullName = fullName;
        this.address = address;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.role = role;
        this.status = status;
        this.createdAt = createdAt;
        this.deletedAt = deletedAt;
    }
    public UserInfo(long id, String username, String email, String fullName, String role, String status, Instant createdAt) {
        this(id, username, email, fullName,
        null, null, null,
        role, status, createdAt, null);
    }
    public static UserInfo from(UserAccount userAccount) {
        return new UserInfo(
                userAccount.getId(),
                userAccount.getUsername(),
                userAccount.getEmail(),
                userAccount.getFullName(),
                userAccount.getAddress(),
                userAccount.getDateOfBirth(),
                userAccount.getGender(),
                userAccount.getSystemRole().name(),
                userAccount.getStatus().name(),
                userAccount.getCreatedAt(),
                userAccount.getDeletedAt()
        );
    }
    public long getId() {
        return id;
    }
    public String getUsername() {
        return username;
    }
    public String getEmail() {
        return email;
    }
    public String getFullName() {
        return fullName;
    }
    public String getAddress() {
        return address;
    }
    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }
    public String getGender() {
        return gender;
    }
    public String getRole() {
        return role;
    }
    public String getStatus() {
        return status;
    }
    public Instant getCreatedAt() {
        return createdAt;
    }
    public Instant getDeletedAt() {
        return deletedAt;
    }
    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("username", username);
        map.put("email", email);
        map.put("fullName", fullName);
        map.put("address", address);
        map.put("dateOfBirth", dateOfBirth);
        map.put("gender", gender);
        map.put("role", role);
        map.put("status", status);
        map.put("createdAt", createdAt);
        map.put("deletedAt", deletedAt);
        return map;
    }
}
