package com.chatsystem.backend.service;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.EntityInfo;
import com.chatsystem.backend.model.EntityResponderInfo;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.model.SystemRole;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.EntityMessageRepository;
import com.chatsystem.backend.repository.EntityRepository;
import com.chatsystem.backend.repository.EntityThreadRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class EntityService {
    private static final String QUEUED = "QUEUED";
    private static final String ASSIGNED = "ASSIGNED";
    private static final String RESOLVED = "RESOLVED";
    private static final System.Logger LOGGER = System.getLogger(EntityService.class.getName());

    private final ConnectionFactory factory;
    private final EntityRepository entities;
    private final EntityThreadRepository threads;
    private final EntityMessageRepository messages;
    private final SessionService sessions;
    private final PresenceService presence;

    public EntityService(ConnectionFactory factory, EntityRepository entities, EntityThreadRepository threads,
                         EntityMessageRepository messages, SessionService sessions, PresenceService presence) {
        this.factory = factory;
        this.entities = entities;
        this.threads = threads;
        this.messages = messages;
        this.sessions = sessions;
        this.presence = presence;
    }

    public EntityInfo save(String token, EntityInfo entity) throws SQLException {
        requireAdmin(token);
        if (entity.id() < 0) throw new IllegalArgumentException("Invalid entity ID.");
        String identifier = requiredText(entity.identifier(), "identifier");
        if (!identifier.matches("[A-Za-z0-9_.-]{2,64}")) {
            throw new IllegalArgumentException("Identifier must use 2–64 letters, digits, dots, underscores or hyphens.");
        }
        EntityInfo normalized = new EntityInfo(entity.id(), identifier, requiredText(entity.displayName(), "displayName"),
                clean(entity.description()), clean(entity.avatarRef()), entity.enabled(), false);
        return transaction(true, tx -> {
            EntityInfo saved = entities.save(tx, normalized);
            if (saved.enabled()) dispatchQueued(tx, saved.id());
            return withAvailability(saved, responders(tx, saved.id()));
        });
    }

    public void setMember(String token, long entityId, long userId, boolean present) throws SQLException {
        requireAdmin(token);
        transaction(true, tx -> {
            requireEntity(tx, entityId);
            entities.setMember(tx, entityId, userId, present);
            if (!present) requeueInvalidAssignments(tx, userId);
            dispatchQueued(tx, entityId);
            return null;
        });
    }

    public void setDuty(String token, long entityId, boolean onDuty) throws SQLException {
        long actorId = requireUser(token).getId();
        transaction(true, tx -> {
            entities.setDuty(tx, entityId, actorId, onDuty);
            if (onDuty) dispatchQueued(tx, entityId);
            return null;
        });
    }

    public Map<String, Object> state(String token, Long actingEntityId) throws SQLException {
        UserAccount actor = requireUser(token);
        long actorId = actor.getId();
        boolean admin = actor.getSystemRole() == SystemRole.ADMIN;
        List<EntityInfo> represented = entities.listRepresented(actorId);
        Set<Long> representedIds = new LinkedHashSet<>();
        for (EntityInfo entity : represented) representedIds.add(entity.id());
        if (actingEntityId != null && !representedIds.contains(actingEntityId)) {
            throw new SQLException("You no longer represent this entity.", "42501");
        }

        List<EntityInfo> directory = admin ? entities.listForAdmin(actorId) : entities.listDirectory(actorId);
        List<Map<String, Object>> directoryData = new ArrayList<>();
        List<Map<String, Object>> representedData = new ArrayList<>();
        List<Map<String, Object>> responderData = new ArrayList<>();
        try (Connection connection = factory.getConnection()) {
            for (EntityInfo entity : directory) {
                List<EntityResponderInfo> members = responders(connection, entity.id());
                Map<String, Object> data = withAvailability(entity, members).toMap();
                directoryData.add(data);
                if (representedIds.contains(entity.id())) representedData.add(data);
                if (admin || representedIds.contains(entity.id())) {
                    for (EntityResponderInfo member : members) responderData.add(member.toMap());
                }
            }
        }
        return Map.of("entities", directoryData, "representedEntities", representedData, "responders", responderData,
                "conversations", threads.listFor(actorId, actingEntityId).stream().map(ConversationInfo::toMap).toList());
    }

    public ConversationInfo open(String token, long entityId) throws SQLException {
        long actorId = requireUser(token).getId();
        return transaction(true, tx -> {
            ConversationInfo thread = threads.openOrFind(tx, entityId, actorId);
            if (!QUEUED.equals(thread.getAssignmentStatus())) return thread;
            dispatchQueued(tx, entityId);
            return threads.openOrFind(tx, entityId, actorId);
        });
    }

    public MessageInfo send(String token, long threadId, Long actingEntityId, String content) throws SQLException {
        long actorId = requireUser(token).getId();
        String text = requiredText(content, "content");
        return transaction(true, tx -> {
            ConversationInfo thread = requireLockedThread(tx, threadId);
            MessageInfo message = messages.append(tx, threadId, actorId, actingEntityId, text);
            if (RESOLVED.equals(thread.getAssignmentStatus())) {
                threads.requeue(tx, threadId);
            }
            if (!ASSIGNED.equals(thread.getAssignmentStatus())) {
                dispatchQueued(tx, thread.getEntityId());
            }
            return message;
        });
    }

    public ConversationInfo transfer(String token, long threadId, long entityId, long targetUserId) throws SQLException {
        long actorId = requireUser(token).getId();
        return transaction(true, tx -> {
            ConversationInfo thread = requireManagedThread(tx, actorId, threadId, entityId);
            if (targetUserId == actorId || targetUserId == thread.getRequesterId()) {
                throw new IllegalArgumentException("Choose another responder who did not open this conversation.");
            }
            if (!presence.isOnline(targetUserId)) {
                throw new IllegalArgumentException("The selected responder must be online and on duty.");
            }
            threads.updateAssignment(tx, threadId, targetUserId, ASSIGNED, thread.getQueueOrder());
            return threads.lockThread(tx, threadId);
        });
    }

    public ConversationInfo resolve(String token, long threadId, long entityId) throws SQLException {
        long actorId = requireUser(token).getId();
        return transaction(true, tx -> {
            ConversationInfo thread = requireManagedThread(tx, actorId, threadId, entityId);
            threads.updateAssignment(tx, threadId, actorId, RESOLVED, thread.getQueueOrder());
            return threads.lockThread(tx, threadId);
        });
    }

    public Map<String, Object> history(String token, long threadId, Long actingEntityId, Long before, Long after,
                                       int limit) throws SQLException {
        long actorId = requireUser(token).getId();
        requireVisibleThread(actorId, threadId, actingEntityId);
        List<MessageInfo> page = messages.page(actorId, threadId, actingEntityId, before, after, limit);
        boolean more = false;
        if (page.size() == limit) {
            long boundary = page.get(page.size() - 1).getSequence();
            more = !(after == null ? messages.page(actorId, threadId, actingEntityId, boundary, null, 1)
                    : messages.page(actorId, threadId, actingEntityId, null, boundary, 1)).isEmpty();
        }
        if (after == null) Collections.reverse(page);
        return Map.of("messages", page.stream().map(MessageInfo::toMap).toList(), "more", more);
    }

    public List<MessageInfo> search(String token, long threadId, Long actingEntityId, String query, int limit)
            throws SQLException {
        long actorId = requireUser(token).getId();
        requireVisibleThread(actorId, threadId, actingEntityId);
        List<MessageInfo> found = messages.search(actorId, threadId, actingEntityId, query, limit);
        Collections.reverse(found);
        return found;
    }

    public void markRead(String token, long threadId, Long actingEntityId, long throughSeq) throws SQLException {
        long actorId = requireUser(token).getId();
        transaction(false, tx -> {
            messages.markRead(tx, actorId, threadId, actingEntityId, throughSeq);
            return null;
        });
    }

    public void hide(String token, long threadId, Long actingEntityId, List<Long> messageIds) throws SQLException {
        long actorId = requireUser(token).getId();
        transaction(false, tx -> {
            messages.hide(tx, actorId, threadId, actingEntityId, messageIds);
            return null;
        });
    }

    public long clear(String token, long threadId, Long actingEntityId) throws SQLException {
        long actorId = requireUser(token).getId();
        return transaction(false, tx -> messages.clear(tx, actorId, threadId, actingEntityId));
    }

    public void onHeartbeat(String token) {
        try {
            long userId = requireUser(token).getId();
            transaction(true, tx -> {
                // Reconcile assignments if an earlier account-change notification failed.
                requeueThreads(tx, threads.invalidAssignedIds(tx));
                for (long entityId : threads.queuedEntityIdsForResponder(tx, userId)) dispatchQueued(tx, entityId);
                return null;
            });
        } catch (SQLException | SecurityException failure) {
            LOGGER.log(System.Logger.Level.WARNING, "Could not refresh entity assignments after heartbeat", failure);
        }
    }

    public void onAccountUnavailable(long userId) {
        try {
            transaction(true, tx -> {
                requeueInvalidAssignments(tx, userId);
                return null;
            });
        } catch (SQLException failure) {
            LOGGER.log(System.Logger.Level.WARNING, "Could not refresh entity assignments after account change", failure);
        }
    }

    private void requeueInvalidAssignments(Connection tx, long userId) throws SQLException {
        requeueThreads(tx, threads.invalidAssignedIds(tx, userId));
    }

    private void requeueThreads(Connection tx, List<Long> threadIds) throws SQLException {
        Set<Long> affected = new LinkedHashSet<>();
        for (long id : threadIds) {
            ConversationInfo thread = requireLockedThread(tx, id);
            threads.requeue(tx, id);
            affected.add(thread.getEntityId());
        }
        for (long entityId : affected) dispatchQueued(tx, entityId);
    }

    private void dispatchQueued(Connection tx, long entityId) throws SQLException {
        List<Long> queued = threads.queuedIds(tx, entityId);
        if (queued.isEmpty() || !requireEntity(tx, entityId).enabled()) return;

        Map<Long, Long> load = new HashMap<>();
        for (EntityResponderInfo member : responders(tx, entityId)) {
            if (member.onDuty() && member.online()) {
                load.put(member.userId(), threads.countAssigned(tx, member.userId()));
            }
        }
        if (load.isEmpty()) return;

        Comparator<Long> priority = Comparator.comparingLong((Long id) -> load.get(id)).thenComparingLong(Long::longValue);
        for (long threadId : queued) {
            ConversationInfo thread = requireLockedThread(tx, threadId);
            List<Long> candidates = load.keySet().stream().filter(id -> !id.equals(thread.getRequesterId()))
                    .sorted(priority).toList();
            for (long responder : candidates) {
                if (threads.tryAssign(tx, threadId, responder, thread.getQueueOrder())) {
                    load.put(responder, load.get(responder) + 1);
                    break;
                }
                // An account can be locked by administration while the queue is being processed.
                load.remove(responder);
            }
        }
    }

    private List<EntityResponderInfo> responders(Connection tx, long entityId) throws SQLException {
        List<EntityResponderInfo> result = new ArrayList<>();
        for (EntityResponderInfo member : entities.listMembers(tx, entityId)) {
            result.add(new EntityResponderInfo(entityId, member.userId(), member.displayName(), member.onDuty(),
                    presence.isOnline(member.userId())));
        }
        return result;
    }

    private EntityInfo withAvailability(EntityInfo entity, List<EntityResponderInfo> members) {
        boolean available = entity.enabled() && members.stream().anyMatch(member -> member.onDuty() && member.online());
        return new EntityInfo(entity.id(), entity.identifier(), entity.displayName(), entity.description(),
                entity.avatarRef(), entity.enabled(), available);
    }

    private EntityInfo requireEntity(Connection tx, long id) throws SQLException {
        EntityInfo entity = entities.findById(tx, id);
        if (entity == null) throw new SQLException("Entity does not exist.", "02000");
        return entity;
    }

    private ConversationInfo requireLockedThread(Connection tx, long id) throws SQLException {
        ConversationInfo thread = threads.lockThread(tx, id);
        if (thread == null) throw new SQLException("Thread is unavailable.", "42501");
        return thread;
    }

    private ConversationInfo requireManagedThread(Connection tx, long actorId, long threadId, long entityId)
            throws SQLException {
        ConversationInfo thread = requireLockedThread(tx, threadId);
        if (!Objects.equals(thread.getAssignedResponderId(), actorId) || !ASSIGNED.equals(thread.getAssignmentStatus())
                || !threads.canRead(tx, actorId, entityId, threadId)) {
            throw new SQLException("Only the current assigned responder may manage this thread.", "42501");
        }
        return thread;
    }

    private void requireVisibleThread(long actorId, long threadId, Long actingEntityId) throws SQLException {
        try (Connection connection = factory.getConnection()) {
            if (!threads.canRead(connection, actorId, actingEntityId, threadId)) {
                throw new SQLException("Thread is unavailable.", "42501");
            }
        }
    }

    private UserAccount requireUser(String token) throws SQLException {
        UserAccount actor = sessions.requireUser(token);
        if (actor == null) throw new SecurityException("Invalid or expired session token.");
        return actor;
    }

    private void requireAdmin(String token) throws SQLException {
        if (requireUser(token).getSystemRole() != SystemRole.ADMIN) {
            throw new SQLException("System administrator permission is required.", "42501");
        }
    }

    private static String requiredText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " cannot be empty.");
        return value.strip();
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private <T> T transaction(boolean assignmentWrite, Transaction<T> work) throws SQLException {
        try (Connection tx = factory.getConnection()) {
            tx.setAutoCommit(false);
            try {
                if (assignmentWrite) {
                    // Load is shared across entities, so take the same lock before any assignment row lock.
                    try (var lock = tx.prepareStatement("""
                            SELECT pg_advisory_xact_lock(hashtextextended('relay.entity.assignment', 0))
                            """)) {
                        lock.execute();
                    }
                }
                T result = work.run(tx);
                tx.commit();
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    tx.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    @FunctionalInterface
    private interface Transaction<T> {
        T run(Connection tx) throws SQLException;
    }
}
