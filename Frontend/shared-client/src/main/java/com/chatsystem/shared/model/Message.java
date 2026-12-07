package com.chatsystem.shared.model;

import com.chatsystem.shared.crypto.EncryptedPayload;
import java.time.Instant;
import java.util.Objects;

/** Immutable text message. Hiding/clearing history belongs to the viewing user's state. */
public final class Message {
    private final long id;
    private final long onBehalfOfEntityId;
    public long getOnBehalfOfEntityId() { return onBehalfOfEntityId; }
    private final long conversationId;
    private final long senderId;
    private final long sequence;
    private final String content;
    private final Instant sentAt;
    private final EncryptedPayload payload;
    private final boolean readable;

    public Message(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt) {
        this(id, conversationId, senderId, sequence, content, sentAt, null, true);
    }

    public Message(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt,
                   EncryptedPayload payload, boolean readable) {
        this(id, conversationId, senderId, sequence, content, sentAt, payload, readable, 0);
    }

    public Message(long id, long conversationId, long senderId, long sequence, String content, Instant sentAt,
                   EncryptedPayload payload, boolean readable, long onBehalfOfEntityId) {
        this.onBehalfOfEntityId = onBehalfOfEntityId;
        this.payload = payload;
        this.readable = readable;
        if (sequence <= 0) throw new IllegalArgumentException("Message sequence must be positive");
        this.id = id;
        this.conversationId = conversationId;
        this.senderId = senderId;
        this.sequence = sequence;
        this.content = Objects.requireNonNull(content);
        this.sentAt = Objects.requireNonNull(sentAt);
    }

    public EncryptedPayload getPayload() { return payload; }
    public boolean isReadable() { return readable; }

    public Message decrypted(String text) {
        return new Message(id, conversationId, senderId, sequence, text, sentAt, payload, true, onBehalfOfEntityId);
    }

    public long getId() { return id; }

    public long getConversationId() { return conversationId; }

    public long getSenderId() { return senderId; }

    public long getSequence() { return sequence; }

    public String getContent() { return content; }

    public Instant getSentAt() { return sentAt; }
}
