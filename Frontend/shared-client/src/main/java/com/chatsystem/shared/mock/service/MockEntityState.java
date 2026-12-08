package com.chatsystem.shared.mock.service;

import com.chatsystem.shared.mock.MockDataStore;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.UserStatus;
import javafx.beans.InvalidationListener;
import javafx.beans.property.*;
import javafx.collections.*;
import java.util.*;

/** One store-owned routing policy. Frontend-only; callers serialize commands on the FX thread. */
public final class MockEntityState {
    final MockDataStore store;
    final ObservableList<OrganizationalEntity> entities = FXCollections.observableArrayList();
    final ObservableList<EntityResponder> responders = FXCollections.observableArrayList();
    final ReadOnlyIntegerWrapper revision = new ReadOnlyIntegerWrapper();
    private long order;
    private boolean dispatching;
    public MockEntityState(MockDataStore store) {
        this.store = store;
        store.getUsers().addListener((InvalidationListener) ignored -> changed());
    }
    public List<UserAccount> getEntityAccounts() { return entities.stream().map(OrganizationalEntity::getAccount).toList(); }
    EntityResponder member(long entity, long user) {
        return responders.stream().filter(r -> r.getEntityId() == entity && r.getUserId() == user).findFirst().orElse(null);
    }
    OrganizationalEntity entity(long id) { return entities.stream().filter(e -> e.getId() == id).findFirst().orElse(null); }
    List<UserAccount> eligible(long id) {
        var entity = entity(id);
        if (entity == null || !entity.isEnabled()) return List.of();
        return store.getUsers().stream().filter(u -> u.getStatus() == UserStatus.ACTIVE && u.isOnline())
                .filter(u -> { var r = member(id, u.getId()); return r != null && r.isOnDuty(); })
                .sorted(Comparator.comparingLong(UserAccount::getId)).toList();
    }
    List<UserAccount> eligibleFor(Conversation conversation) {
        return eligible(conversation.getEntityId()).stream()
                .filter(user -> user.getId() != conversation.getRequesterId()).toList();
    }
    long nextOrder() { return ++order; }
    void assign(Conversation conversation, long target, String status, long queueOrder) {
        // Publish the assignment before membership notifications so all scopes see final authorization.
        long previous = conversation.getAssignedResponderId();
        if (previous != 0 && previous != conversation.getRequesterId()) store.getMembers().stream()
                .filter(m -> m.getConversationId() == conversation.getId() && m.getUserId() == previous)
                .forEach(m -> m.setLeftAt(java.time.Instant.now()));
        conversation.updateAssignment(target, status, queueOrder);
        store.assignMockResponder(conversation, target);
    }
    void requeue(Conversation conversation) {
        assign(conversation, 0, "QUEUED", nextOrder());
    }
    void changed() {
        if (dispatching) return;
        dispatching = true;
        try {
            var activeUsers = new HashSet<Long>();
            store.getUsers().stream().filter(user -> user.getStatus() == UserStatus.ACTIVE)
                    .forEach(user -> activeUsers.add(user.getId()));
            var invalidAssignments = store.getConversations().stream()
                    .filter(c -> "ASSIGNED".equals(c.getAssignmentStatus()))
                    .filter(c -> c.getAssignedResponderId() == c.getRequesterId()
                            || !activeUsers.contains(c.getAssignedResponderId())
                            || member(c.getEntityId(), c.getAssignedResponderId()) == null)
                    .sorted(Comparator.comparingLong(Conversation::getQueueOrder).thenComparingLong(Conversation::getId))
                    .toList();
            for (var conversation : invalidAssignments) {
                requeue(conversation);
            }
            var queued = store.getConversations().stream().filter(c -> "QUEUED".equals(c.getAssignmentStatus()))
                    .sorted(Comparator.comparingLong(Conversation::getQueueOrder).thenComparingLong(Conversation::getId)).toList();
            for (var conversation : queued) {
                var target = eligibleFor(conversation).stream().min(Comparator
                        .comparingLong((UserAccount user) -> store.getConversations().stream()
                                .filter(c -> "ASSIGNED".equals(c.getAssignmentStatus()) && c.getAssignedResponderId() == user.getId()).count())
                        .thenComparingLong(UserAccount::getId));
                target.ifPresent(user -> assign(conversation, user.getId(), "ASSIGNED", conversation.getQueueOrder()));
            }
        } finally { dispatching = false; }
        revision.set(revision.get() + 1);
    }
}
