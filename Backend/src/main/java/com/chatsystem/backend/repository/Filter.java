package com.chatsystem.backend.repository;

import com.chatsystem.backend.model.UserStatus;

public record Filter(String query, UserStatus status, String sort, int page, int pageSize) {
}
