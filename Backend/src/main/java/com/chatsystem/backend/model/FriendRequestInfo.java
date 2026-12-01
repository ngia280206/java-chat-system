package com.chatsystem.backend.model;

import java.time.Instant;
import java.util.Map;

public class FriendRequestInfo {
    private long id;
    private long senderId;
    private long receiverId;
    private String status;
    private Instant createdAt;
    private Instant respondedAt;

    public FriendRequestInfo(long id, long senderId, long receiverId, String status, Instant createdAt, Instant respondedAt) {
        this.id = id;
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.status = status;
        this.createdAt = createdAt;
        this.respondedAt = respondedAt;
    }
    public Map<String, Object> toMap() {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", id);
        map.put("senderId", senderId);
        map.put("receiverId", receiverId);
        map.put("status", status);
        map.put("createdAt", createdAt);
        map.put("respondedAt", respondedAt);
        return map;
    }
}
