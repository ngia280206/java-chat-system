package com.chatsystem.backend.repository;

import java.time.LocalDate;

public record AccountForm(
        String username,
        String email,
        String fullName,
        String address,
        LocalDate dateOfBirth,
        String gender) {}