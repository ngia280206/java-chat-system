package com.chatsystem.backend.repository;

import java.time.Instant;

public record ReportFilter(
        String query,
        String reportedUsername,
        String status,
        Instant from,
        Instant until,
        String sort,
        Long conversationId,
        int page,
        int pageSize) {
}
