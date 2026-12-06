package com.chatsystem.backend.model;

import java.time.Instant;

public class ReportInfo {
    private long id;
    private long messageId;
    private long reporterId;
    private long reportedUserId;
    private String reportedUsername;
    private String reason;
    private String status;
    private Instant createdAt;
    private String action;
    private String notes;

    public ReportInfo(long id, long messageId, long reporterId, long reportedUserId, String reportedUsername, String reason, String status, Instant createdAt, String action, String notes) {
        this.id = id;
        this.messageId = messageId;
        this.reporterId = reporterId;
        this.reportedUserId = reportedUserId;
        this.reportedUsername = reportedUsername;
        this.reason = reason;
        this.status = status;
        this.createdAt = createdAt;
        this.action = action;
        this.notes = notes;
    }
}
