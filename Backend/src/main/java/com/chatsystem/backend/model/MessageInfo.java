package com.chatsystem.backend.model;

import java.time.Instant;
import java.util.Map;

public class MessageInfo {
    private long id;
    private long conversationId;
    private long senderId;
    private long sequence;
    private String content;
    private Instant sentAt;

    public MessageInfo(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.sequence = sequence;
        this.content = content;
        this.sentAt = sentAt;
    }
    public Map<String, Object> toMap() {
        return Map.of(
                "id", id,
                "conversationId", conversationId,
                "senderId", senderId,
                "sequence", sequence,
                "content", content,
                "sentAt", sentAt
        );
    }
}
