package com.chatsystem.backend.repository;

public record GroupFilter(String query, String sort, int page, int pageSize) {
}
