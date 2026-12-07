package com.chatsystem.shared.service;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.session.IdentityScope;
import com.chatsystem.shared.validation.*;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.collections.*;
import java.util.List;

/** Only entity operations; existing ChatService continues to own all messaging. */
public interface EntityService extends AutoCloseable {
    default boolean isAvailable() { return false; }
    ObservableList<OrganizationalEntity> getEntities();
    ObservableList<EntityResponder> getResponders();
    IdentityScope scope();
    ReadOnlyIntegerProperty revisionProperty();
    default List<UserAccount> users() { return List.of(); }
    default boolean isOnline(long userId) { return users().stream().anyMatch(u -> u.getId() == userId && u.isOnline()); }
    default String userName(long id) { return users().stream().filter(u -> u.getId() == id).map(UserAccount::getDisplayName).findFirst().orElse("Unassigned"); }
    default OrganizationalEntity find(long id) { return getEntities().stream().filter(e -> e.getId() == id).findFirst().orElse(null); }
    default List<OrganizationalEntity> discoverableEntities() { return List.of(); }
    default boolean represents(long entityId) { return false; }
    default boolean isOnDuty(long entityId) { return false; }
    default boolean isEntityAvailable(long entityId) { return false; }
    default List<UserAccount> eligibleResponders(long entityId) { return List.of(); }
    default ValidationResult<OrganizationalEntity> save(long id, String name, String identifier, String description, String avatar, boolean enabled) { return unavailable(); }
    default ValidationResult<Void> addResponder(long entityId, long userId) { return unavailable(); }
    default ValidationResult<Void> removeResponder(long entityId, long userId) { return unavailable(); }
    default ValidationResult<Void> setDuty(long entityId, boolean duty) { return unavailable(); }
    default ValidationResult<Conversation> open(long entityId) { return unavailable(); }
    default ValidationResult<Void> transfer(long conversationId, long targetUserId) { return unavailable(); }
    default ValidationResult<Void> resolve(long conversationId) { return unavailable(); }
    default boolean canAccess(Conversation conversation) { return false; }
    default boolean canReply(Conversation conversation) { return false; }
    default boolean canManage(Conversation conversation) { return false; }
    @Override default void close() { }
    private static <T> ValidationResult<T> unavailable() { return ValidationResult.failure(List.of(ValidationError.global("Organizational entities require backend support. Use the explicit frontend demo."))); }
    static EntityService unavailableService() {
        return new EntityService() {
            private final IdentityScope scope = new IdentityScope();
            private final ReadOnlyIntegerWrapper revision = new ReadOnlyIntegerWrapper();
            public ObservableList<OrganizationalEntity> getEntities() { return FXCollections.emptyObservableList(); }
            public ObservableList<EntityResponder> getResponders() { return FXCollections.emptyObservableList(); }
            public IdentityScope scope() { return scope; }
            public ReadOnlyIntegerProperty revisionProperty() { return revision.getReadOnlyProperty(); }
        };
    }
}
