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
    private String encryptionMode;
    private final Long entityId;
    private final Long requesterId;
    private final String requesterDisplayName;
    private final Long assignedResponderId;
    private final Long queueOrder;
    private final String assignmentStatus;
    private Long readThroughSequence;
    public ConversationInfo(long id, String type, long createdBy, Instant createdAt, String name,
                            String description, UserInfo peer, String lastMessagePreview, Instant lastMessageAt) {
        this(id, type, createdBy, createdAt, name, description, peer, lastMessagePreview, lastMessageAt, "NONE");
    }

    public ConversationInfo(long id, String type, long createdBy, Instant createdAt, String name, String description,
                            UserInfo peer, String lastMessagePreview, Instant lastMessageAt, String encryptionMode) {
        this(id, type, createdBy, createdAt, name, description, peer, lastMessagePreview, lastMessageAt,
                encryptionMode, null, null, null, null, null, null);
    }

    public ConversationInfo(long id, Instant createdAt, String name, String description,
                            String lastMessagePreview, Instant lastMessageAt, long entityId, long requesterId,
                            String requesterDisplayName, Long assignedResponderId, long queueOrder, String assignmentStatus) {
        this(id, "ENTITY", requesterId, createdAt, name, description, null, lastMessagePreview, lastMessageAt,
                "NONE", entityId, requesterId, requesterDisplayName, assignedResponderId, queueOrder, assignmentStatus);
    }

    private ConversationInfo(long id, String type, long createdBy, Instant createdAt, String name, String description,
                             UserInfo peer, String lastMessagePreview, Instant lastMessageAt, String encryptionMode,
                             Long entityId, Long requesterId, String requesterDisplayName,
                             Long assignedResponderId, Long queueOrder, String assignmentStatus) {
        this.id = id;
        this.type = type;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.name = name;
        this.description = description;
        this.peer = peer;
        this.lastMessagePreview = lastMessagePreview;
        this.lastMessageAt = lastMessageAt;
        this.encryptionMode = encryptionMode;
        this.entityId = entityId;
        this.requesterId = requesterId;
        this.requesterDisplayName = requesterDisplayName;
        this.assignedResponderId = assignedResponderId;
        this.queueOrder = queueOrder;
        this.assignmentStatus = assignmentStatus;
    }
    public String getType() {
        return type;
    }
    public String getEncryptionMode() {
        return encryptionMode;
    }
    public long getId() {
        return id;
    }
    public Long getEntityId() {
        return entityId;
    }
    public Long getRequesterId() {
        return requesterId;
    }
    public Long getAssignedResponderId() {
        return assignedResponderId;
    }
    public Long getQueueOrder() {
        return queueOrder;
    }
    public String getAssignmentStatus() {
        return assignmentStatus;
    }
    public void setReadThroughSequence(long sequence) {
        this.readThroughSequence = sequence;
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
        map.put("encryptionMode", encryptionMode);
        if (entityId != null) {
            map.put("entityId", entityId);
            map.put("requesterId", requesterId);
            map.put("requesterDisplayName", requesterDisplayName);
            map.put("assignedResponderId", assignedResponderId);
            map.put("queueOrder", queueOrder);
            map.put("assignmentStatus", assignmentStatus);
            if (readThroughSequence != null) map.put("readThroughSequence", readThroughSequence);
        }
        return map;
    }
}
