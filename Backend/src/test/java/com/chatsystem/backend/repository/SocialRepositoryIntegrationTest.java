package com.chatsystem.backend.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SocialRepositoryIntegrationTest extends SocialChatRepositoryFixture {
    @Test void requestOwnershipAndFriendshipRoundTrip() throws Exception {
        var request = social.sendRequest(first, second).toMap();
        long requestId = id(request);
        assertEquals("PENDING", request.get("status"));
        assertNull(request.get("respondedAt"));
        assertEquals(1, social.findIncomingRequests(second).size());
        assertEquals(1, social.findOutgoingRequests(first).size());
        assertTrue(social.findRequestParticipants(second).stream().anyMatch(user -> user.getId() == first));
        assertEquals("42501", sqlFailure(() -> social.respondRequest(outsider, requestId, "ACCEPTED")).getSQLState());
        assertEquals("42501", sqlFailure(() -> social.respondRequest(first, requestId, "ACCEPTED")).getSQLState());
        assertEquals("23505", sqlFailure(() -> social.sendRequest(second, first)).getSQLState());
        var accepted = social.respondRequest(second, requestId, "ACCEPTED").toMap();
        assertNotNull(accepted.get("respondedAt"));
        assertTrue(social.findFriends(first).stream().anyMatch(user -> user.getId() == second));
        assertTrue(social.removeFriend(second, first));
        assertFalse(social.removeFriend(first, second));
    }

    @Test void blockCancelsRequestsRemovesFriendshipAndFiltersBothDirections() throws Exception {
        long requestId = id(social.sendRequest(first, second).toMap());
        social.blockUser(second, first);
        assertEquals("CANCELLED", social.findOutgoingRequests(first).get(0).toMap().get("status"));
        assertTrue(social.findBlockedUsers(second).stream().anyMatch(user -> user.getId() == first));
        assertFalse(social.findDiscoverableUsers(first).stream().anyMatch(user -> user.getId() == second));
        assertFalse(social.findDiscoverableUsers(second).stream().anyMatch(user -> user.getId() == first));
        assertEquals("23514", sqlFailure(() -> social.sendRequest(first, second)).getSQLState());
        social.unblockUser(second, first);
        requestId = id(social.sendRequest(first, second).toMap());
        social.respondRequest(second, requestId, "ACCEPTED");
        social.blockUser(first, second);
        assertTrue(social.findFriends(first).isEmpty());
        assertTrue(social.findFriends(second).isEmpty());
    }

    @Test void senderCanCancelAndReceiverCanReject() throws Exception {
        long requestId = id(social.sendRequest(first, second).toMap());
        assertEquals("CANCELLED", social.respondRequest(first, requestId, "CANCELLED").toMap().get("status"));
        long next = id(social.sendRequest(first, second).toMap());
        assertEquals("REJECTED", social.respondRequest(second, next, "REJECTED").toMap().get("status"));
        assertTrue(social.findFriends(first).isEmpty());
    }
}
