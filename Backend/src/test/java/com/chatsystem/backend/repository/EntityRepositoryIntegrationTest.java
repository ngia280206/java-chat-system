package com.chatsystem.backend.repository;

import com.chatsystem.backend.model.EntityInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EntityRepositoryIntegrationTest extends SocialChatRepositoryFixture {
    private EntityRepository entities;
    private EntityThreadRepository threads;
    private EntityMessageRepository entityMessages;
    private long entityId;

    @BeforeEach void createEntity() throws Exception {
        entities = new EntityRepository(repositoryFactory);
        threads = new EntityThreadRepository(repositoryFactory);
        entityMessages = new EntityMessageRepository(repositoryFactory);
        String identifier = "entity_" + UUID.randomUUID().toString().replace("-", "");
        var entity = entities.save(tx, new EntityInfo(0, identifier, "Support", null, null, true, false));
        assertNotNull(entity.avatarRef());
        entityId = entity.id();
        entities.setMember(tx, entityId, second, true);
        entities.setDuty(tx, entityId, second, true);
    }

    @Test void resolvedThreadCanBeRequeuedWithItsHistory() throws Exception {
        assertTrue(entities.listDirectory(first).stream().anyMatch(entity -> entity.id() == entityId));
        assertTrue(entities.listRepresented(second).stream().anyMatch(entity -> entity.id() == entityId));
        assertTrue(entities.listMembers(entityId).get(0).onDuty());

        var thread = threads.openOrFind(tx, entityId, first).toMap();
        long threadId = id(thread);
        long queueOrder = (Long) thread.get("queueOrder");
        assertTrue(threads.queuedIds(tx, entityId).contains(threadId));
        assertEquals(threadId, id(threads.lockThread(tx, threadId).toMap()));
        threads.updateAssignment(tx, threadId, second, "ASSIGNED", queueOrder);
        assertEquals(1, threads.countAssigned(tx, second));
        assertEquals(1, entityMessages.append(tx, threadId, first, null, "First request").getSequence());
        var reply = entityMessages.append(tx, threadId, second, entityId, "Support reply");
        assertEquals(second, reply.toMap().get("senderId"));
        assertEquals(entityId, reply.toMap().get("onBehalfOfEntityId"));
        threads.updateAssignment(tx, threadId, second, "RESOLVED", queueOrder);
        assertEquals(0, threads.countAssigned(tx, second));
        var resolved = threads.openOrFind(tx, entityId, first).toMap();
        assertEquals(threadId, id(resolved));
        assertEquals("RESOLVED", resolved.get("assignmentStatus"));
        assertEquals("42501", sqlFailure(() ->
                entityMessages.append(tx, threadId, second, entityId, "Still resolved")).getSQLState());
        assertEquals("23514", sqlFailure(() ->
                entityMessages.append(tx, threadId, first, null, "   ")).getSQLState());

        var beforeReopen = tx.setSavepoint();
        assertEquals(3, entityMessages.append(tx, threadId, first, null, "Follow-up").getSequence());
        threads.requeue(tx, threadId);
        tx.rollback(beforeReopen);
        assertEquals("RESOLVED", threads.lockThread(tx, threadId).toMap().get("assignmentStatus"));
        assertEquals(3, entityMessages.append(tx, threadId, first, null, "Follow-up").getSequence());
        threads.requeue(tx, threadId);
        var reopened = threads.lockThread(tx, threadId).toMap();
        assertEquals("QUEUED", reopened.get("assignmentStatus"));
        assertNull(reopened.get("assignedResponderId"));
        assertTrue((Long) reopened.get("queueOrder") > queueOrder);
        assertEquals(List.of(1L, 2L, 3L), entityMessages.page(first, threadId, null, 0L, 50).stream()
                .map(message -> message.getSequence()).toList());
        assertTrue(entityMessages.page(second, threadId, entityId, null, null, 50).isEmpty());
    }

    @Test void transferRevokesAccessAndVisibilitySettingsStayPersonal() throws Exception {
        var thread = threads.openOrFind(tx, entityId, first).toMap();
        long threadId = id(thread);
        long queueOrder = (Long) thread.get("queueOrder");
        threads.updateAssignment(tx, threadId, second, "ASSIGNED", queueOrder);
        var original = entityMessages.append(tx, threadId, first, null, "Percent % literal");
        long messageId = id(original.toMap());
        assertEquals("42501", sqlFailure(() ->
                entityMessages.hide(tx, second, threadId, entityId, List.of(messageId, Long.MAX_VALUE))).getSQLState());
        assertEquals(1, entityMessages.search(second, threadId, entityId, "%", 50).size());
        entityMessages.hide(tx, second, threadId, entityId, List.of(messageId, messageId));
        entityMessages.hide(tx, second, threadId, entityId, List.of(messageId));
        assertEquals("", threads.listFor(second, entityId).get(0).toMap().get("lastMessagePreview"));
        assertEquals(1, entityMessages.search(first, threadId, "literal", 50).size());

        entities.setMember(tx, entityId, outsider, true);
        entities.setDuty(tx, entityId, outsider, true);
        threads.updateAssignment(tx, threadId, outsider, "ASSIGNED", queueOrder);
        assertTrue(entityMessages.page(second, threadId, entityId, null, null, 50).isEmpty());
        assertEquals(1, entityMessages.page(outsider, threadId, entityId, null, null, 50).size());
        entityMessages.markRead(tx, outsider, threadId, entityId, 1);
        assertEquals(1, entityMessages.clear(tx, outsider, threadId, entityId));
        assertTrue(entityMessages.page(outsider, threadId, entityId, null, null, 50).isEmpty());
        assertEquals(1, entityMessages.page(first, threadId, null, null, 50).size());
        assertEquals(2, entityMessages.append(tx, threadId, first, null, "Next message").getSequence());
        assertEquals(2, entityMessages.page(outsider, threadId, entityId, null, null, 50).get(0).getSequence());
        entities.setMember(tx, entityId, outsider, false);
        assertEquals(List.of(threadId), threads.invalidAssignedIds(tx, outsider));
        assertTrue(threads.listFor(outsider, entityId).isEmpty());
    }
}
