package com.chatsystem.backend.model;

import java.time.Instant;
import java.time.LocalDate;

public class UserAccount {
    private long id;
    private String username;
    private String password_hash;
    private String email;
    private String fullName;
    private LocalDate dateOfBirth;
    private String gender;
    private String address;
    private SystemRole systemRole;
    private UserStatus status;
    private Instant createdAt;
    private Instant deletedAt;

    public UserAccount(long user_id, String username, String email, String password_hash, String full_name, LocalDate date_of_birth, String gender, String address, SystemRole system_role, UserStatus status, Instant created_at, Instant deleted_at) {
        this.id = user_id;
        this.username = username;
        this.email = email;
        this.password_hash = password_hash;
        this.fullName = full_name;
        this.dateOfBirth = date_of_birth;
        this.gender = gender;
        this.address = address;
        this.systemRole = system_role;
        this.status = status;
        this.createdAt = created_at;
        this.deletedAt = deleted_at;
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
    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }
    public String getGender() {
        return gender;
    }
    public String getAddress() {
        return address;
    }
    public SystemRole getSystemRole() {
        return systemRole;
    }
    public UserStatus getStatus() {
        return status;
    }
    public Instant getCreatedAt() {
        return createdAt;
    }
    public Instant getDeletedAt() {
        return deletedAt;
    }
    public String getPassword_Hash() {
        return password_hash;
    }
}
