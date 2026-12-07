package com.chatsystem.shared.mock.service;

import com.chatsystem.shared.mock.MockDataStore;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.service.EntityService;
import com.chatsystem.shared.session.*;
import com.chatsystem.shared.validation.*;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.*;
import java.util.*;

/** Session-bound authorization over store-owned mock routing. No controller chooses assignments. */
public final class InMemoryEntityService implements EntityService {
    private final javafx.collections.transformation.FilteredList<OrganizationalEntity> visibleEntities;
    private final javafx.collections.transformation.FilteredList<EntityResponder> visibleResponders;
    private final MockEntityState state;
    private final UserSession session;
    private final IdentityScope scope;
    private final ChangeListener<Number> membershipChanged = (o, a, b) -> { refreshViews(); validateScope(); };
    private final ChangeListener<UserAccount> sessionChanged = (o, a, b) -> scopeReset();
    private final ChangeListener<Number> scopeChanged = (o, a, b) -> validateScope();
    public InMemoryEntityService(MockDataStore store, UserSession session, IdentityScope scope) {
        this.state = store.entityState(); this.session = session; this.scope = scope;
        visibleEntities = new javafx.collections.transformation.FilteredList<>(state.entities);
        visibleResponders = new javafx.collections.transformation.FilteredList<>(state.responders);
        refreshViews();
        state.revision.addListener(membershipChanged);
        session.currentUserProperty().addListener(sessionChanged);
        scope.entityIdProperty().addListener(scopeChanged);
    }
    private void scopeReset() { scope.select(0); refreshViews(); }
    private boolean visibleEntity(OrganizationalEntity entity) {
        var user = actor();
        return user != null && (admin() || entity.isEnabled() || state.member(entity.getId(), user.getId()) != null
                || state.store.getConversations().stream().anyMatch(c -> c.getEntityId() == entity.getId() && c.getRequesterId() == user.getId()));
    }
    private void refreshViews() {
        visibleEntities.setPredicate(this::visibleEntity);
        visibleResponders.setPredicate(r -> actor() != null && (admin() || state.member(r.getEntityId(), actor().getId()) != null));
    }
    @Override public OrganizationalEntity find(long id) {
        var entity = state.entity(id); return entity != null && visibleEntity(entity) ? entity : null;
    }
    @Override public List<OrganizationalEntity> discoverableEntities() {
        return actor() == null || scope.getEntityId() != 0 ? List.of() : state.entities.stream().filter(OrganizationalEntity::isEnabled).toList();
    }
    private void validateScope() { if (scope.getEntityId() != 0 && !represents(scope.getEntityId())) scope.select(0); }
    @Override public boolean isAvailable() { return true; }
    @Override public IdentityScope scope() { return scope; }
    @Override public ReadOnlyIntegerProperty revisionProperty() { return state.revision.getReadOnlyProperty(); }
    @Override public ObservableList<OrganizationalEntity> getEntities() { return FXCollections.unmodifiableObservableList(visibleEntities); }
    @Override public ObservableList<EntityResponder> getResponders() { return FXCollections.unmodifiableObservableList(visibleResponders); }
    @Override public List<UserAccount> users() { return actor() == null ? List.of() : List.copyOf(state.store.getUsers()); }
    private UserAccount actor() {
        var user = session.getCurrentUser();
        return user != null && user.getStatus() == UserStatus.ACTIVE && state.store.getUsers().contains(user) ? user : null;
    }
    private boolean admin() { return actor() != null && "ADMIN".equals(actor().getSystemRole()); }
    @Override public boolean represents(long entityId) {
        var entity = find(entityId);
        return actor() != null && entity != null && entity.isEnabled() && state.member(entityId, actor().getId()) != null;
    }
    @Override public boolean isOnDuty(long entityId) {
        var member = actor() == null ? null : state.member(entityId, actor().getId());
        return member != null && member.isOnDuty();
    }
    @Override public boolean isEntityAvailable(long entityId) { return !state.eligible(entityId).isEmpty(); }
    @Override public List<UserAccount> eligibleResponders(long entityId) { return actor() == null ? List.of() : state.eligible(entityId); }
    @Override public ValidationResult<OrganizationalEntity> save(long id, String name, String identifier, String description, String avatar, boolean enabled) {
        if (!admin()) return fail("Administrator access required");
        if (name == null || name.isBlank()) return field("name", "Name is required");
        if (identifier == null || !identifier.strip().matches("[A-Za-z0-9_.-]{2,64}")) return field("identifier", "Use 2–64 letters, numbers, dots, underscores or hyphens");
        String key = identifier.strip();
        if (state.entities.stream().anyMatch(e -> e.getId() != id && e.getAccount().getUsername().equalsIgnoreCase(key))
                || users().stream().anyMatch(u -> u.getUsername().equalsIgnoreCase(key))) return field("identifier", "Identifier is already in use");
        var entity = find(id);
        if (id != 0 && entity == null) return fail("Entity no longer exists");
        if (entity == null) {
            long next = Math.max(state.store.getUsers().stream().mapToLong(UserAccount::getId).max().orElse(0),
                    state.entities.stream().mapToLong(OrganizationalEntity::getId).max().orElse(0)) + 1;
            entity = new OrganizationalEntity(UserAccount.organizational(next, name.strip(), key, Objects.requireNonNullElse(description, "").strip()), enabled);
            state.entities.add(entity);
        } else entity.getAccount().updateProfile(name.strip(), key, Objects.requireNonNullElse(description, "").strip());
        entity.getAccount().setAvatar(avatar); entity.setEnabled(enabled);
        final var saved = entity;
        state.store.getConversations().stream().filter(c -> c.getEntityId() == saved.getId())
                .forEach(c -> c.updateDetails(saved.getAccount().getDisplayName(), saved.getAccount().getBio()));
        state.changed();
        return ValidationResult.success(entity);
    }
    @Override public ValidationResult<Void> addResponder(long entityId, long userId) {
        if (!admin()) return fail("Administrator access required");
        if (find(entityId) == null || users().stream().noneMatch(u -> u.getId() == userId && u.getStatus() == UserStatus.ACTIVE)) return fail("Choose an active personal user and an entity");
        if (state.member(entityId, userId) == null) state.responders.add(new EntityResponder(entityId, userId));
        state.changed(); return ValidationResult.success(null);
    }
    @Override public ValidationResult<Void> removeResponder(long entityId, long userId) {
        if (!admin()) return fail("Administrator access required");
        if (find(entityId) == null) return fail("Choose an entity");
        state.responders.removeIf(r -> r.getEntityId() == entityId && r.getUserId() == userId);
        state.store.getConversations().stream().filter(c -> c.getEntityId() == entityId && c.getAssignedResponderId() == userId)
                .sorted(Comparator.comparingLong(Conversation::getQueueOrder)).forEach(c -> {
                    if (!"RESOLVED".equals(c.getAssignmentStatus())) state.assign(c, 0, "QUEUED", state.nextOrder());
                });
        state.changed(); return ValidationResult.success(null);
    }
    @Override public ValidationResult<Void> setDuty(long entityId, boolean duty) {
        if (!represents(entityId)) return fail("Authorized membership in an enabled entity required");
        state.member(entityId, actor().getId()).setOnDuty(duty); state.changed(); return ValidationResult.success(null);
    }
    @Override public ValidationResult<Conversation> open(long entityId) {
        var entity = find(entityId);
        if (actor() == null || scope.getEntityId() != 0 || entity == null || !entity.isEnabled()) return fail("Choose an enabled entity from your personal identity");
        var existing = state.store.getConversations().stream().filter(c -> c.getEntityId() == entityId && c.getRequesterId() == actor().getId()
                && !"RESOLVED".equals(c.getAssignmentStatus())).findFirst();
        var conversation = existing.orElseGet(() -> state.store.createMockEntityConversation(actor().getId(), entity, state.nextOrder()));
        state.changed(); return ValidationResult.success(conversation);
    }
    private Conversation conversation(long id) { return state.store.getConversations().stream().filter(c -> c.getId() == id).findFirst().orElse(null); }
    @Override public boolean canAccess(Conversation c) {
        if (actor() == null || c == null || c.getEntityId() == 0) return false;
        if (scope.getEntityId() == 0) return c.getRequesterId() == actor().getId();
        return scope.getEntityId() == c.getEntityId() && represents(c.getEntityId()) && c.getAssignedResponderId() == actor().getId();
    }
    @Override public boolean canReply(Conversation c) {
        var entity = c == null ? null : find(c.getEntityId());
        return canAccess(c) && entity != null && entity.isEnabled() && !"RESOLVED".equals(c.getAssignmentStatus());
    }
    @Override public boolean canManage(Conversation c) {
        return canReply(c) && scope.getEntityId() == c.getEntityId() && c.getAssignedResponderId() == actor().getId();
    }
    @Override public ValidationResult<Void> transfer(long conversationId, long targetUserId) {
        var c = conversation(conversationId);
        if (!canManage(c)) return fail("Only the assigned responder can transfer this conversation");
        if (targetUserId == actor().getId() || state.eligible(c.getEntityId()).stream().noneMatch(u -> u.getId() == targetUserId)) return fail("Choose another online, on-duty responder");
        state.assign(c, targetUserId, "ASSIGNED", c.getQueueOrder()); state.changed(); return ValidationResult.success(null);
    }
    @Override public ValidationResult<Void> resolve(long conversationId) {
        var c = conversation(conversationId);
        if (!canManage(c)) return fail("Only the assigned responder can resolve this conversation");
        c.updateAssignment(c.getAssignedResponderId(), "RESOLVED", c.getQueueOrder()); state.changed(); return ValidationResult.success(null);
    }
    private static <T> ValidationResult<T> fail(String message) { return ValidationResult.failure(List.of(ValidationError.global(message))); }
    private static <T> ValidationResult<T> field(String name, String message) { return ValidationResult.failure(List.of(ValidationError.field(name, message))); }
    @Override public void close() {
        state.revision.removeListener(membershipChanged); session.currentUserProperty().removeListener(sessionChanged);
        scope.entityIdProperty().removeListener(scopeChanged);
    }
}
