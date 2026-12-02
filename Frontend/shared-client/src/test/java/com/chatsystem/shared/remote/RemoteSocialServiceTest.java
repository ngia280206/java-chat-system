package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RemoteSocialServiceTest {
    private final RemoteTestClient client = new RemoteTestClient();
    private final AtomicReference<String> token = new AtomicReference<>("session-a");
    private final RemoteSocialService social = new RemoteSocialService(client, token::get, Runnable::run);

    private Map<String, Object> state(boolean online) {
        Map<String, Object> request = new HashMap<>(Map.of("id", 8, "senderId", 3L, "receiverId", 1,
                "createdAt", "2026-01-01T00:00:00Z", "status", "PENDING"));
        request.put("respondedAt", null);
        return Map.of("users", List.of(RemoteTestClient.user(1, "Me", true), RemoteTestClient.user(2, "Friend", online), RemoteTestClient.user(3, "Sender", false)),
                "friendIds", List.of(2), "discoverableIds", List.of(2L, 3L), "blockedIds", List.of(),
                "incomingRequests", List.of(request), "outgoingRequests", List.of());
    }

    @Test void refreshKeepsUsersListsAndBindingsStableAndMapsRequestParticipants() throws Exception {
        client.handler = request -> state(true);
        var friends = social.getFriends();
        social.refresh();
        var friend = friends.get(0);
        var received = social.getIncomingRequests().get(0);
        assertEquals("Sender", social.findUser(received.getSenderId()).orElseThrow().getDisplayName());
        assertTrue(friend.isOnline());
        var updates = new java.util.concurrent.atomic.AtomicInteger();
        friends.addListener((javafx.collections.ListChangeListener<com.chatsystem.shared.model.UserAccount>) change -> updates.incrementAndGet());
        client.handler = request -> state(false);
        social.refresh();
        assertSame(friends, social.getFriends());
        assertSame(friend, friends.get(0));
        assertSame(friend, social.getDiscoverableUsers().get(0));
        assertSame(received, social.getIncomingRequests().get(0));
        assertFalse(friend.isOnline());
        assertTrue(updates.get() > 0);
        assertThrows(UnsupportedOperationException.class, friends::clear);
    }

    @Test void rejectedResponsesAndNetworkErrorsDoNotReplaceGoodCache() throws Exception {
        client.handler = request -> state(true);
        social.refresh();
        client.handler = request -> { throw new IOException("Disconnected"); };
        assertThrows(IOException.class, social::refresh);
        assertEquals(1, social.getFriends().size());
        assertFalse(social.sendRequest(3).isSuccess());
        assertEquals("session-a", client.requests.get(client.requests.size() - 1).getToken());
        social.clear();
        assertTrue(social.getFriends().isEmpty());
        assertTrue(social.findUser(3).isEmpty());
    }

    @Test void queuedResultsFromPriorTokenAndPriorRunAreDiscarded() throws Exception {
        List<Runnable> pending = new ArrayList<>();
        var delayed = new RemoteSocialService(client, token::get, pending::add);
        client.handler = request -> state(true);
        delayed.refresh();
        token.set("session-b");
        pending.forEach(Runnable::run); pending.clear();
        assertTrue(delayed.getFriends().isEmpty());
        delayed.refresh();
        delayed.clear();
        pending.forEach(Runnable::run); pending.clear();
        assertTrue(delayed.getFriends().isEmpty());
        delayed.refresh();
        pending.forEach(Runnable::run);
        assertEquals(1, delayed.getFriends().size());
    }

    @Test void resolvingRequestRemovesItFromPendingListWithoutDiscardingItsFinalState() throws Exception {
        client.handler = request -> state(false);
        social.refresh();
        var received = social.getIncomingRequests().get(0);
        client.handler = request -> {
            if (!request.getType().equals("SOCIAL_STATE")) return Map.of();
            Map<String, Object> next = new HashMap<>(state(false));
            Map<String, Object> accepted = new HashMap<>((Map<String, Object>) ((List<?>) next.get("incomingRequests")).get(0));
            accepted.put("status", "ACCEPTED"); accepted.put("respondedAt", "2026-01-01T00:01:00Z");
            next.put("incomingRequests", List.of(accepted));
            return next;
        };
        assertTrue(social.acceptRequest(8).isSuccess());
        assertTrue(social.getIncomingRequests().isEmpty());
        assertEquals(com.chatsystem.shared.model.status.FriendRequestStatus.ACCEPTED, received.getStatus());
        assertNotNull(received.getRespondedAt());
    }

    @Test void resolvedHistoryIsExcludedFromBothPendingLists() throws Exception {
        client.handler = request -> {
            Map<String, Object> next = new HashMap<>(state(false));
            List<Map<String, Object>> requests = new ArrayList<>();
            for (String status : List.of("PENDING", "ACCEPTED", "REJECTED", "CANCELLED")) {
                Map<String, Object> item = new HashMap<>(Map.of("id", requests.size() + 8,
                        "senderId", 3, "receiverId", 1, "createdAt", "2026-01-01T00:00:00Z", "status", status));
                if (!status.equals("PENDING")) item.put("respondedAt", "2026-01-01T00:01:00Z");
                requests.add(item);
            }
            next.put("incomingRequests", requests);
            next.put("outgoingRequests", requests);
            return next;
        };
        social.refresh();
        assertEquals(List.of(8L), social.getIncomingRequests().stream().map(r -> r.getId()).toList());
        assertEquals(List.of(8L), social.getOutgoingRequests().stream().map(r -> r.getId()).toList());
    }

    @Test void unchangedSnapshotDoesNotInvalidateFriendRowsButRealChangesStillPublish() throws Exception {
        client.handler = request -> {
            Map<String, Object> next = new HashMap<>(state(true));
            var friend = RemoteTestClient.user(2, new String("Friend"), true);
            friend.put("username", new String("user2"));
            next.put("users", List.of(RemoteTestClient.user(1, "Me", true), friend,
                    RemoteTestClient.user(3, "Sender", false)));
            return next;
        };
        social.refresh();
        var friend = social.getFriends().get(0);
        var updates = new java.util.concurrent.atomic.AtomicInteger();
        social.getFriends().addListener((javafx.collections.ListChangeListener<com.chatsystem.shared.model.UserAccount>) c -> updates.incrementAndGet());
        social.refresh();
        social.refresh();
        assertEquals(0, updates.get(), "Identical polling responses must not redraw friend action buttons");
        client.handler = request -> state(false);
        social.refresh();
        assertSame(friend, social.getFriends().get(0));
        assertFalse(friend.isOnline());
        assertTrue(updates.get() > 0);
    }

    @Test void anActionQueuedForTheOldIdentityCannotUseTheNewIdentitiesToken() {
        token.set("session-b");
        assertThrows(IOException.class, () -> social.withSession("session-a", () -> social.blockUser(2)));
        assertTrue(client.requests.isEmpty());
    }

    @Test void queuedActionsCannotRestartTheServiceAfterAppShutdown() {
        social.close();
        assertFalse(social.blockUser(2).isSuccess());
        assertThrows(IOException.class, social::refresh);
        assertTrue(client.requests.isEmpty());
    }
}
