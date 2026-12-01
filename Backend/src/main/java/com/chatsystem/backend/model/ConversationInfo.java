package com.chatsystem.backend.model;

import java.time.Instant;
import java.util.Map;

public class ConversationInfo {
    private long id;
    private String type;
    private long createdBy;
    private Instant createdAt;
    private String name;
    private String description;
    private UserInfo peer;
    private String lastMessagePreview;
    private Instant lastMessageAt;

    public ConversationInfo(long id, String type, long createdBy, Instant createdAt, String name, String description, UserInfo peer, String lastMessagePreview, Instant lastMessageAt) {
        this.id = id;
        this.type = type;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.name = name;
        this.description = description;
        this.peer = peer;
        this.lastMessagePreview = lastMessagePreview;
        this.lastMessageAt = lastMessageAt;
    }
    public String getType() {
        return type;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", id);
        map.put("type", type);
        map.put("createdBy", createdBy);
        map.put("createdAt", createdAt);
        map.put("name", name);
        map.put("description", description);
        map.put("peer", peer != null ? peer.toMap() : null);
        map.put("lastMessagePreview", lastMessagePreview);
        map.put("lastMessageAt", lastMessageAt);
        return map;
    }
}
