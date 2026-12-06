package com.chatsystem.backend.repository;

import java.time.Instant;

import com.chatsystem.backend.model.GroupRole;

public record MemberRow(
        long conversationId,
        long userId,
        String username,
        String fullName,
        GroupRole groupRole,
        Instant joinedAt) {
}
