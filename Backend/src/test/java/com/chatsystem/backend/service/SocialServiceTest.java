package com.chatsystem.backend.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.FriendRequestInfo;
import com.chatsystem.backend.model.UserInfo;
import com.chatsystem.backend.repository.SocialRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SocialServiceTest extends AccountServiceFixture {
    private final SessionService sessions = new SessionService(users);
    private final PresenceService presence = new PresenceService(sessions, Clock.systemUTC(), Duration.ofSeconds(30));
    private final String token = sessions.createSessionToken(1);
    private final UserInfo friend = new UserInfo(2, "friend", "friend@example.com", "Friend", "USER", "ACTIVE", Instant.EPOCH);
    private final UserInfo participant = new UserInfo(3, "sender", "sender@example.com", "Sender", "USER", "ACTIVE", Instant.EPOCH);
    private long actor;
    private String responseStatus;
    private final SocialRepository repository = new SocialRepository(null) {
        @Override public List<UserInfo> findFriends(long id) { actor = id; return List.of(friend); }
        @Override public List<UserInfo> findDiscoverableUsers(long id) { return List.of(friend); }
        @Override public List<UserInfo> findBlockedUsers(long id) { return List.of(); }
        @Override public List<UserInfo> findRequestParticipants(long id) { return List.of(participant); }
        @Override public List<FriendRequestInfo> findIncomingRequests(long id) {
            return List.of(new FriendRequestInfo(8, 3, id, "PENDING", Instant.EPOCH, null));
        }
        @Override public List<FriendRequestInfo> findOutgoingRequests(long id) { return List.of(); }
        @Override public FriendRequestInfo respondRequest(long id, long requestId, String status) {
            actor = id;
            responseStatus = status;
            return new FriendRequestInfo(requestId, 3, id, status, Instant.EPOCH, Instant.EPOCH);
        }
        @Override public boolean removeFriend(long id, long target) { return false; }
    };
    private final SocialService social = new SocialService(repository, sessions, presence);

    @Test void stateDeduplicatesUsersAndIncludesRequestNamesAndPresence() throws Exception {
        presence.heartbeat(token);
        Map<String, Object> state = social.getState(token);
        List<?> people = (List<?>) state.get("users");
        assertEquals(3, people.size());
        assertEquals(List.of(2L), state.get("friendIds"));
        assertEquals(List.of(2L), state.get("discoverableIds"));
        Map<?, ?> sender = (Map<?, ?>) people.stream().filter(value ->
                Long.valueOf(3).equals(((Map<?, ?>) value).get("id"))).findFirst().orElseThrow();
        assertEquals("Sender", sender.get("fullName"));
        Map<?, ?> current = (Map<?, ?>) people.stream().filter(value ->
                Long.valueOf(1).equals(((Map<?, ?>) value).get("id"))).findFirst().orElseThrow();
        assertEquals(true, current.get("online"));
        assertEquals(1, actor);
    }

    @Test void validatesSessionAndTargetsBeforeRepositoryWrites() throws Exception {
        assertThrows(SecurityException.class, () -> social.getState("invalid"));
        assertThrows(SecurityException.class, () -> social.acceptRequest(null, 8));
        assertThrows(IllegalArgumentException.class, () -> social.sendRequest(token, 1));
        assertThrows(IllegalArgumentException.class, () -> social.blockUser(token, 0));
        assertThrows(IllegalArgumentException.class, () -> social.rejectRequest(token, -1));
        assertThrows(IllegalArgumentException.class, () -> social.removeFriend(token, 2));
        social.acceptRequest(token, 8);
        assertEquals("ACCEPTED", responseStatus);
        social.rejectRequest(token, 8);
        assertEquals("REJECTED", responseStatus);
        social.cancelRequest(token, 8);
        assertEquals("CANCELLED", responseStatus);
        assertEquals(1, actor);
    }
}
