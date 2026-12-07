package com.chatsystem.shared.model;

import javafx.beans.property.*;

/** Organizational profile extends the existing account, without personal login credentials. */
public final class OrganizationalEntity {
    private final UserAccount account;
    private final ReadOnlyBooleanWrapper enabled = new ReadOnlyBooleanWrapper(true);
    public OrganizationalEntity(UserAccount account, boolean enabled) { this.account = account; this.enabled.set(enabled); }
    public long getId() { return account.getId(); }
    public UserAccount getAccount() { return account; }
    public boolean isEnabled() { return enabled.get(); }
    public ReadOnlyBooleanProperty enabledProperty() { return enabled.getReadOnlyProperty(); }
    public void setEnabled(boolean value) { enabled.set(value); }
    @Override public String toString() { return account.getDisplayName(); }
}
