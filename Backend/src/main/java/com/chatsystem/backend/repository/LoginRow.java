package com.chatsystem.backend.repository;

import java.time.Instant;

public record LoginRow(long loginId, long userId, String username, String fullName, Instant loggedInAt) {
}
