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
    private byte[] ciphertext;
    private byte[] nonce;
    private Integer keyVersion;
    private final Long onBehalfOfEntityId;
    public MessageInfo(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt) {
        this(id, conversationId, senderId, sequence, content, sentAt, null, null, null);
    }

    public MessageInfo(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt,
                       byte[] ciphertext, byte[] nonce, Integer keyVersion) {
        this(id, conversationId, senderId, sequence, content, sentAt, ciphertext, nonce, keyVersion, null);
    }

    public MessageInfo(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt,
                       Long onBehalfOfEntityId) {
        this(id, conversationId, senderId, sequence, content, sentAt, null, null, null, onBehalfOfEntityId);
    }

    private MessageInfo(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt,
                        byte[] ciphertext, byte[] nonce, Integer keyVersion, Long onBehalfOfEntityId) {
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.sequence = sequence;
        this.content = content;
        this.sentAt = sentAt;
        this.ciphertext = ciphertext;
        this.nonce = nonce;
        this.keyVersion = keyVersion;
        this.onBehalfOfEntityId = onBehalfOfEntityId;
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
        map.put("ciphertext", ciphertext == null ? null
            : java.util.Base64.getEncoder().encodeToString(ciphertext));

        map.put("nonce", nonce == null ? null
            : java.util.Base64.getEncoder().encodeToString(nonce));

        map.put("keyVersion", keyVersion);
        if (onBehalfOfEntityId != null) {
            map.put("onBehalfOfEntityId", onBehalfOfEntityId);
        }
        return map;
    }
}
