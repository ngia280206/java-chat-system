package com.chatsystem.shared.model;

import javafx.beans.property.*;

public final class EntityResponder {
    private final long entityId, userId;
    private final ReadOnlyBooleanWrapper onDuty = new ReadOnlyBooleanWrapper();
    public EntityResponder(long entityId, long userId) { this.entityId = entityId; this.userId = userId; }
    public long getEntityId() { return entityId; }
    public long getUserId() { return userId; }
    public boolean isOnDuty() { return onDuty.get(); }
    public ReadOnlyBooleanProperty onDutyProperty() { return onDuty.getReadOnlyProperty(); }
    public void setOnDuty(boolean value) { onDuty.set(value); }
}
