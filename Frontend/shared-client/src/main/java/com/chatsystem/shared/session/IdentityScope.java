package com.chatsystem.shared.session;

import javafx.beans.property.ReadOnlyLongProperty;
import javafx.beans.property.ReadOnlyLongWrapper;

/** Window-local conversation scope. Zero means the authenticated personal identity. */
public final class IdentityScope {
    private final ReadOnlyLongWrapper entityId = new ReadOnlyLongWrapper();
    public long getEntityId() { return entityId.get(); }
    public ReadOnlyLongProperty entityIdProperty() { return entityId.getReadOnlyProperty(); }
    public void select(long id) { entityId.set(id); }
}
