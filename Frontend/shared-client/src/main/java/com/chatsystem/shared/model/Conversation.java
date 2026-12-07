package com.chatsystem.shared.model;

import com.chatsystem.shared.model.status.*;
import javafx.beans.property.*;
import java.time.Instant;
import java.util.Objects;

/** UI domain state. Domain mutations are called by services, never controllers. */
public final class Conversation {
    private final long id;
    private long entityId, requesterId;
    private final ReadOnlyLongWrapper assignedResponderId = new ReadOnlyLongWrapper();
    private final ReadOnlyStringWrapper assignmentStatus = new ReadOnlyStringWrapper("");
    private long queueOrder;
    public long getEntityId() { return entityId; }
    public long getRequesterId() { return requesterId; }
    public long getAssignedResponderId() { return assignedResponderId.get(); }
    public ReadOnlyLongProperty assignedResponderIdProperty() { return assignedResponderId.getReadOnlyProperty(); }
    public String getAssignmentStatus() { return assignmentStatus.get(); }
    public ReadOnlyStringProperty assignmentStatusProperty() { return assignmentStatus.getReadOnlyProperty(); }
    public long getQueueOrder() { return queueOrder; }
    public void initializeEntity(long entityId, long requesterId, long order) {
        this.entityId = entityId; this.requesterId = requesterId; updateAssignment(0, "QUEUED", order);
    }
    public void updateAssignment(long responderId, String status, long order) {
        assignedResponderId.set(responderId); assignmentStatus.set(status); queueOrder = order;
    }
    private final ConversationType type;
    private final String encryptionMode;
    private final long createdBy;
    private final Instant createdAt;
    private final ReadOnlyStringWrapper name = new ReadOnlyStringWrapper(this, "name");
    private final ReadOnlyStringWrapper description = new ReadOnlyStringWrapper(this, "description");
    private final ReadOnlyStringWrapper lastMessagePreview = new ReadOnlyStringWrapper(this, "lastMessagePreview");
    private final ReadOnlyObjectWrapper<Instant> lastMessageAt = new ReadOnlyObjectWrapper<>(this, "lastMessageAt");

    public Conversation(long id, ConversationType type, long createdBy, Instant createdAt, String name, String description) {
        this(id, type, createdBy, createdAt, name, description, "NONE");
    }

    public Conversation(long id, ConversationType type, long createdBy, Instant createdAt, String name,
                        String description, String encryptionMode) {
        if (!"NONE".equals(encryptionMode) && !"E2EE".equals(encryptionMode)) throw new IllegalArgumentException("Unknown encryption mode");
        this.encryptionMode = encryptionMode;
        this.id = id;
        this.type = Objects.requireNonNull(type);
        this.createdBy = createdBy;
        this.createdAt = Objects.requireNonNull(createdAt);
        updateDetails(name, description);
        lastMessagePreview.set("");
    }

    public long getId() { return id; }

    public ConversationType getType() { return type; }

    public boolean isEncrypted() { return "E2EE".equals(encryptionMode); }
    public String getEncryptionMode() { return encryptionMode; }

    public long getCreatedBy() { return createdBy; }

    public Instant getCreatedAt() { return createdAt; }

    public String getName() { return name.get(); }
    public ReadOnlyStringProperty nameProperty() { return name.getReadOnlyProperty(); }

    public String getDescription() { return description.get(); }
    public ReadOnlyStringProperty descriptionProperty() { return description.getReadOnlyProperty(); }

    public String getLastMessagePreview() { return lastMessagePreview.get(); }
    public ReadOnlyStringProperty lastMessagePreviewProperty() { return lastMessagePreview.getReadOnlyProperty(); }

    public Instant getLastMessageAt() { return lastMessageAt.get(); }
    public ReadOnlyObjectProperty<Instant> lastMessageAtProperty() { return lastMessageAt.getReadOnlyProperty(); }

    public void updateDetails(String name, String description) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(description);
        this.name.set(name);
        this.description.set(description);
    }

    public void updatePreview(String preview, Instant sentAt) {
        Objects.requireNonNull(preview);
        Objects.requireNonNull(sentAt);
        this.lastMessageAt.set(sentAt);
        this.lastMessagePreview.set(preview);
    }
}
