package com.chatsystem.shared.mock.service;

import com.chatsystem.shared.mock.*;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.session.IdentityScope;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntityWorkflowTest {
    private final MockDataStore store = MockFixtures.createEntityDemoStore();
    private final InMemoryAuthService adminAuth = login("relay.admin@example.com");
    private final InMemoryAuthService customerAuth = login(MockFixtures.DEMO_EMAIL);
    private final InMemoryAuthService firstAuth = login("mia.tran@example.com");
    private final InMemoryAuthService secondAuth = login("noah.wilson@example.com");
    private final IdentityScope customerScope = new IdentityScope(), firstScope = new IdentityScope(), secondScope = new IdentityScope();
    private final InMemoryEntityService admin = new InMemoryEntityService(store, adminAuth.getSession(), new IdentityScope());
    private final InMemoryEntityService customer = new InMemoryEntityService(store, customerAuth.getSession(), customerScope);
    private final InMemoryEntityService first = new InMemoryEntityService(store, firstAuth.getSession(), firstScope);
    private final InMemoryEntityService second = new InMemoryEntityService(store, secondAuth.getSession(), secondScope);
    private final InMemoryChatService customerChat = new InMemoryChatService(store, customerAuth.getSession(), customer);
    private final InMemoryChatService firstChat = new InMemoryChatService(store, firstAuth.getSession(), first);
    private final InMemoryChatService secondChat = new InMemoryChatService(store, secondAuth.getSession(), second);

    private InMemoryAuthService login(String email) {
        var auth = new InMemoryAuthService(store);
        assertTrue(auth.login(email, MockFixtures.DEMO_PASSWORD, false).isSuccess());
        return auth;
    }
    private OrganizationalEntity entity() {
        var entity = admin.save(0, "Support", "support", "Help with Relay", "", true).value().orElseThrow();
        assertTrue(admin.addResponder(entity.getId(), 2).isSuccess());
        assertTrue(admin.addResponder(entity.getId(), 4).isSuccess());
        return entity;
    }
    private void available(OrganizationalEntity entity) {
        store.getUsers().stream().filter(u -> u.getId() == 2 || u.getId() == 4).forEach(u -> u.setOnline(true));
        assertTrue(first.setDuty(entity.getId(), true).isSuccess());
        assertTrue(second.setDuty(entity.getId(), true).isSuccess());
        firstScope.select(entity.getId()); secondScope.select(entity.getId());
    }

    @Test void transferPreservesHistoryAndRevokesCachedAccess() {
        var entity = entity(); available(entity);
        var conversation = customer.open(entity.getId()).value().orElseThrow();
        assertEquals(2, conversation.getAssignedResponderId());
        var original = customerChat.sendMessage(conversation.getId(), "Please help").value().orElseThrow();
        assertTrue(firstChat.selectConversation(conversation.getId()).isSuccess());
        var cached = firstChat.getMessages(conversation.getId());
        var reply = firstChat.sendMessage(conversation.getId(), "Hello").value().orElseThrow();
        assertEquals(2, reply.getSenderId()); assertEquals(entity.getId(), reply.getOnBehalfOfEntityId());
        assertFalse(second.transfer(conversation.getId(), 2).isSuccess());
        assertTrue(first.transfer(conversation.getId(), 4).isSuccess());
        assertEquals(4, conversation.getAssignedResponderId()); assertTrue(cached.isEmpty());
        assertNull(firstChat.getSelectedConversation());
        assertFalse(firstChat.sendMessage(conversation.getId(), "stale").isSuccess());
        assertEquals(original.getId(), secondChat.getMessages(conversation.getId()).get(0).getId());
        assertEquals(2, secondChat.getMessages(conversation.getId()).size());
        assertTrue(secondChat.sendMessage(conversation.getId(), "Continuing").isSuccess());
        assertEquals(3, customerChat.getMessages(conversation.getId()).size());
    }

    @Test void requesterReopensResolvedConversationBySendingToTheSameHistory() {
        var entity = entity();
        available(entity);
        var conversation = customer.open(entity.getId()).value().orElseThrow();
        long id = conversation.getId();
        var original = customerChat.sendMessage(id, "Please help").value().orElseThrow();
        assertTrue(first.resolve(id).isSuccess());

        assertSame(conversation, customer.open(entity.getId()).value().orElseThrow());
        assertEquals("RESOLVED", conversation.getAssignmentStatus());
        assertFalse(firstChat.sendMessage(id, "Responder cannot reopen").isSuccess());
        assertFalse(customerChat.sendMessage(id, "   ").isSuccess());
        assertTrue(admin.save(entity.getId(), "Support", "support", "", "", false).isSuccess());
        assertFalse(customerChat.sendMessage(id, "Entity disabled").isSuccess());
        assertEquals("RESOLVED", conversation.getAssignmentStatus());
        assertTrue(admin.save(entity.getId(), "Support", "support", "", "", true).isSuccess());
        firstScope.select(entity.getId());
        secondScope.select(entity.getId());

        assertTrue(first.setDuty(entity.getId(), false).isSuccess());
        assertTrue(second.setDuty(entity.getId(), false).isSuccess());
        var followUp = customerChat.sendMessage(id, "I need more help").value().orElseThrow();
        assertEquals(id, followUp.getConversationId());
        assertEquals(original.getSequence() + 1, followUp.getSequence());
        assertEquals(0, followUp.getOnBehalfOfEntityId());
        assertEquals("QUEUED", conversation.getAssignmentStatus());
        assertEquals(0, conversation.getAssignedResponderId());
        assertTrue(firstChat.getMessages(id).isEmpty());
        assertSame(conversation, customer.open(entity.getId()).value().orElseThrow());

        assertTrue(second.setDuty(entity.getId(), true).isSuccess());
        assertEquals("ASSIGNED", conversation.getAssignmentStatus());
        assertEquals(4, conversation.getAssignedResponderId());
        assertEquals(java.util.List.of(original, followUp), secondChat.getMessages(id));
    }

    @Test void fifoAndLowestLoadAssignmentAreDeterministic() {
        var entity = entity();
        var one = customer.open(entity.getId()).value().orElseThrow();
        var otherAuth = login("casey.brown@example.com");
        var other = new InMemoryEntityService(store, otherAuth.getSession(), new IdentityScope());
        var two = other.open(entity.getId()).value().orElseThrow();
        assertEquals("QUEUED", one.getAssignmentStatus());
        available(entity);
        assertEquals(2, one.getAssignedResponderId());
        // First responder becomes eligible first and drains FIFO without a capacity ceiling.
        assertEquals(2, two.getAssignedResponderId());
        var thirdAuth = login("emma.davis@example.com");
        var third = new InMemoryEntityService(store, thirdAuth.getSession(), new IdentityScope());
        assertEquals(4, third.open(entity.getId()).value().orElseThrow().getAssignedResponderId());
        assertSame(one, customer.open(entity.getId()).value().orElseThrow());
    }

    @Test void lockingOrDeletingTheAssignedResponderRequeuesWithHistory() {
        var entity = entity();
        available(entity);
        var conversation = customer.open(entity.getId()).value().orElseThrow();
        long id = conversation.getId();
        var message = customerChat.sendMessage(id, "Please help").value().orElseThrow();
        var firstHistory = firstChat.getMessages(id);
        assertEquals(2, conversation.getAssignedResponderId());

        try (var accounts = new InMemoryAdminService(store)) {
            assertTrue(accounts.lockUser(2, "Test restriction").isSuccess());
            assertEquals(4, conversation.getAssignedResponderId());
            assertTrue(firstHistory.isEmpty());
            assertEquals(message.getId(), secondChat.getMessages(id).get(0).getId());

            assertTrue(accounts.deleteUser(4).isSuccess());
            assertEquals("QUEUED", conversation.getAssignmentStatus());
            assertEquals(0, conversation.getAssignedResponderId());
            assertTrue(secondChat.getMessages(id).isEmpty());
            assertEquals(message.getId(), customerChat.getMessages(id).get(0).getId());
        }
    }

    @Test void requesterIsExcludedFromAssignmentAndTransfer() {
        var entity = entity();
        available(entity);
        firstScope.select(0);
        assertTrue(second.setDuty(entity.getId(), false).isSuccess());
        var conversation = first.open(entity.getId()).value().orElseThrow();
        assertEquals("QUEUED", conversation.getAssignmentStatus());
        assertEquals(0, conversation.getAssignedResponderId());

        assertTrue(second.setDuty(entity.getId(), true).isSuccess());
        assertEquals(4, conversation.getAssignedResponderId());
        assertFalse(second.transfer(conversation.getId(), 2).isSuccess());
        assertEquals(4, conversation.getAssignedResponderId());
    }

    @Test void scopeDisableAndMembershipChangesAreAuthoritative() {
        var entity = entity(); available(entity);
        var conversation = customer.open(entity.getId()).value().orElseThrow();
        assertTrue(firstChat.getConversations().contains(conversation));
        firstScope.select(0);
        assertFalse(firstChat.getConversations().contains(conversation));
        assertFalse(firstChat.selectConversation(conversation.getId()).isSuccess());
        firstScope.select(entity.getId());
        assertTrue(admin.save(entity.getId(), "Support", "support", "Help", "", false).isSuccess());
        assertFalse(customerChat.sendMessage(conversation.getId(), "disabled").isSuccess());
        assertTrue(customer.getEntities().stream().noneMatch(OrganizationalEntity::isEnabled));
        assertTrue(admin.save(entity.getId(), "Support", "support", "Help", "", true).isSuccess());
        assertTrue(admin.removeResponder(entity.getId(), 2).isSuccess());
        assertEquals(0, firstScope.getEntityId());
        assertEquals(4, conversation.getAssignedResponderId());
        assertFalse(firstChat.sendMessage(conversation.getId(), "removed").isSuccess());
        assertFalse(customer.save(0, "Bad", "bad", "", "", true).isSuccess());
        assertFalse(admin.save(0, "Duplicate", "SUPPORT", "", "", true).isSuccess());
        assertFalse(admin.addResponder(entity.getId(), MockFixtures.LOCKED_USER_ID).isSuccess());
    }

    @Test void personalEditorsCannotClaimAnEntityIdentifier() {
        entity();
        var profile = new InMemoryProfileService(store, customerAuth.getSession());
        assertFalse(profile.updateProfile("Alex", "support", "", com.chatsystem.shared.model.status.ProfileVisibility.FRIENDS_ONLY).isSuccess());
        var users = new InMemoryAdminService(store);
        assertFalse(users.updateUser(2, "Mia", "support", "mia.tran@example.com", "", null, "Not specified").isSuccess());
        users.close();
    }

    @Test void reportServiceCannotUseMembershipFromAnotherIdentityScope() {
        var entity = entity(); available(entity);
        var conversation = customer.open(entity.getId()).value().orElseThrow();
        var message = customerChat.sendMessage(conversation.getId(), "Please help").value().orElseThrow();
        var reports = new InMemoryReportService(store, firstAuth.getSession(), first);
        firstScope.select(0);
        assertFalse(reports.submitReport(message.getId(), message.getSenderId(), "test").isSuccess());
        firstScope.select(entity.getId());
        assertTrue(reports.submitReport(message.getId(), message.getSenderId(), "test").isSuccess());
        reports.close();
    }

    @Test void discoveryRequiresActivePersonalSessionAndExcludesDisabledEntities() {
        var enabled = entity();
        admin.save(0, "Hidden", "hidden", "", "", false);
        assertEquals(java.util.List.of(enabled), customer.discoverableEntities());
        firstScope.select(enabled.getId());
        // Scope selection is rejected until a valid membership exists; entity() added it.
        assertTrue(first.discoverableEntities().isEmpty());
        store.getUsers().stream().filter(u -> u.getId() == 1).findFirst().orElseThrow()
                .setStatus(com.chatsystem.shared.model.status.UserStatus.LOCKED);
        assertTrue(customer.discoverableEntities().isEmpty());
        assertTrue(customer.getEntities().isEmpty()); assertTrue(customer.getResponders().isEmpty());
        assertTrue(customer.users().isEmpty());
        customerAuth.logout(); assertTrue(customer.getEntities().isEmpty());
    }

    @Test void offDutyPreventsNewAssignmentButKeepsExistingConversationAndFailedTransferIsAtomic() {
        var entity = entity(); available(entity);
        var conversation = customer.open(entity.getId()).value().orElseThrow();
        first.setDuty(entity.getId(), false); second.setDuty(entity.getId(), false);
        assertEquals(2, conversation.getAssignedResponderId());
        assertTrue(firstChat.sendMessage(conversation.getId(), "Finishing my current work").isSuccess());
        assertFalse(first.transfer(conversation.getId(), 4).isSuccess());
        assertEquals(2, conversation.getAssignedResponderId());
        var auth = login("casey.brown@example.com");
        var another = new InMemoryEntityService(store, auth.getSession(), new IdentityScope());
        var queued = another.open(entity.getId()).value().orElseThrow();
        assertEquals("QUEUED", queued.getAssignmentStatus());
        assertTrue(admin.save(entity.getId(), "Support", "support", "", "", false).isSuccess());
        assertFalse(second.setDuty(entity.getId(), true).isSuccess());
        assertTrue(admin.save(entity.getId(), "Support", "support", "", "", true).isSuccess());
        second.setDuty(entity.getId(), true);
        assertEquals(4, queued.getAssignedResponderId());
        assertEquals(2, conversation.getAssignedResponderId());
    }
}
