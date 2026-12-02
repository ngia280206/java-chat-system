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
        assertResolvedRequest(requestId, "ACCEPTED");
        assertTrue(social.findFriends(first).stream().anyMatch(user -> user.getId() == second));
        assertTrue(social.removeFriend(second, first));
        assertFalse(social.removeFriend(first, second));
    }

    @Test void blockCancelsRequestsRemovesFriendshipAndFiltersBothDirections() throws Exception {
        long requestId = id(social.sendRequest(first, second).toMap());
        social.blockUser(second, first);
        assertResolvedRequest(requestId, "CANCELLED");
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
        assertResolvedRequest(requestId, "CANCELLED");
        long next = id(social.sendRequest(first, second).toMap());
        assertEquals(next, id(social.findIncomingRequests(second).get(0).toMap()));
        assertEquals(next, id(social.findOutgoingRequests(first).get(0).toMap()));
        assertEquals("REJECTED", social.respondRequest(second, next, "REJECTED").toMap().get("status"));
        assertResolvedRequest(next, "REJECTED");
        assertTrue(social.findFriends(first).isEmpty());
    }

    @Test void resolvedRequestsDoNotHideOtherPendingRequests() throws Exception {
        long resolved = id(social.sendRequest(first, second).toMap());
        long outgoing = id(social.sendRequest(first, outsider).toMap());
        long incoming = id(social.sendRequest(outsider, second).toMap());
        social.respondRequest(second, resolved, "ACCEPTED");

        var sent = social.findOutgoingRequests(first);
        var received = social.findIncomingRequests(second);
        assertEquals(1, sent.size());
        assertEquals(1, received.size());
        assertEquals(outgoing, id(sent.get(0).toMap()));
        assertEquals(incoming, id(received.get(0).toMap()));
        assertEquals("PENDING", sent.get(0).toMap().get("status"));
        assertEquals("PENDING", received.get(0).toMap().get("status"));
    }

    private void assertResolvedRequest(long requestId, String status) throws Exception {
        assertTrue(social.findIncomingRequests(second).isEmpty());
        assertTrue(social.findOutgoingRequests(first).isEmpty());
        try (var statement = tx.prepareStatement("SELECT status::text FROM chat.friend_requests WHERE request_id = ?")) {
            statement.setLong(1, requestId);
            try (var result = statement.executeQuery()) {
                assertTrue(result.next(), "Resolved requests must remain in database history");
                assertEquals(status, result.getString(1));
            }
        }
    }
}
