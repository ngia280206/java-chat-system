package com.chatsystem.backend.repository;

import java.time.Instant;

public record StatsFilter(
        String query,
        Instant from,
        Instant until,
        String sort,
        String metric,
        String operator,
        Long threshold) {
}
