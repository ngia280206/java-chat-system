package com.chatsystem.backend.model;

import java.time.Instant;
import java.util.HashMap;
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
    public long getSequence() {
        return sequence;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("conversationId", conversationId);
        map.put("senderId", senderId);
        map.put("sequence", sequence);
        map.put("content", content);
        map.put("sentAt", sentAt);
        return map;
    }
}
