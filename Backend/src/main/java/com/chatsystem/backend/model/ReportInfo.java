package com.chatsystem.backend.model;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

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

    public long getReportedUserId() {
        return reportedUserId;
    }

    public long getReporterId() {
        return reporterId;
    }

    public String getStatus() {
        return status;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("messageId", messageId);
        map.put("reporterId", reporterId);
        map.put("reportedUserId", reportedUserId);
        map.put("reportedUsername", reportedUsername);
        map.put("reason", reason);
        map.put("status", status);
        map.put("createdAt", createdAt);
        map.put("action", action);
        map.put("notes", notes);
        return map;
    }
}
