package com.chatsystem.backend.service;

import java.math.BigInteger;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.handler.*;
import com.chatsystem.backend.model.FriendRequestInfo;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.repository.ConversationRepository;
import com.chatsystem.backend.repository.MessageRepository;
import com.chatsystem.backend.repository.SocialRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BackendHandlersTest extends AccountServiceFixture {
    private final SessionService sessions = new SessionService(users);
    private final String token = sessions.createSessionToken(1);
    private final PresenceService presence = new PresenceService(sessions, Clock.systemUTC(), Duration.ofSeconds(30));
    private SQLException failure;
    private final SocialService social = new SocialService(new SocialRepository(null) {
        @Override public FriendRequestInfo sendRequest(long actor, long target) throws SQLException {
            if (failure != null) throw failure;
            return new FriendRequestInfo(8, actor, target, "PENDING", Instant.EPOCH, null);
        }
    }, sessions, presence);
    private final ConversationRepository conversations = new ConversationRepository(null) {
        @Override public boolean isMember(long actor, long id) { return id == 10; }
    };
    private final ChatService chat = new ChatService(conversations, new MessageRepository(null) {
        @Override public MessageInfo send(long actor, long id, String content) throws SQLException {
            if (failure != null) throw failure;
            return new MessageInfo(90, id, actor, 42, content, Instant.EPOCH);
        }
        @Override public List<MessageInfo> findHistory(long actor, long id, int limit, Long before) { return List.of(); }
        @Override public long clear(long actor, long id) { return 42; }
    }, sessions);
    private final RequestRouter router = new RequestRouter(new AuthHandler(null, null), new SocialHandler(social),
            new ChatHandler(chat, new GroupService(conversations, sessions)), new PresenceHandler(presence, sessions));

    @Test void restrictedRecipientHasSpecificSafeFeedback() {
        failure = new SQLException("Recipient is restricted private database detail", "P2104");
        ApiResponse response = call("MESSAGE_SEND", Map.of("conversationId", 10, "content", "hello"));
        assertError("RECIPIENT_RESTRICTED", response);
        assertEquals("This recipient is currently restricted and cannot receive messages.", response.getMessage());
    }

    @Test void rejectsMalformedNumericIdsWithoutTruncationOrOverflow() {
        for (Object value : List.of(2.5, "2", -1, 0, new BigInteger("9223372036854775809"))) {
            assertError("VALIDATION_ERROR", call("FRIEND_SEND", Map.of("targetId", value)));
        }
        assertError("VALIDATION_ERROR", call("FRIEND_SEND", Map.of()));
        assertError("VALIDATION_ERROR", call("MESSAGES", Map.of("conversationId", 10, "limit", 1.2)));
        assertError("VALIDATION_ERROR", call("MESSAGES", Map.of("conversationId", 10, "limit", 201)));
        assertError("VALIDATION_ERROR", call("MESSAGES", Map.of("conversationId", 10, "beforeSequence", 2, "afterSequence", 0)));
        assertError("VALIDATION_ERROR", call("GROUP_CREATE", Map.of("name", "Group", "memberIds", List.of(2.5))));
    }

    @Test void sqlErrorsMapToStableCodesAndDoNotExposeDatabaseDetails() {
        failure = new SQLException("ERROR: This pair is blocked\n private SQL detail", "23514");
        assertError("BLOCKED", call("FRIEND_SEND", Map.of("targetId", 2)));
        failure = new SQLException("unique constraint private detail", "23505");
        assertError("CONFLICT", call("FRIEND_SEND", Map.of("targetId", 2)));
        failure = new SQLException("permission private detail", "42501");
        assertError("FORBIDDEN", call("FRIEND_SEND", Map.of("targetId", 2)));
        failure = new SQLException("connection private detail", "08006");
        ApiResponse response = call("FRIEND_SEND", Map.of("targetId", 2));
        assertError("INTERNAL_ERROR", response);
        assertFalse(response.getMessage().contains("private"));
    }

    @Test void responseKeepsRequestIdAndDatabaseGeneratedMessageFields() throws Exception {
        ApiRequest request = new ObjectMapper().readValue(
                "{\"requestId\":\"request-25\",\"type\":\"MESSAGE_SEND\",\"token\":\"" + token
                        + "\",\"payload\":{\"conversationId\":10,\"content\":\"Xin chào\",\"senderId\":999}}", ApiRequest.class);
        ApiResponse response = router.handle(request);
        assertTrue(response.isSuccess());
        assertEquals("request-25", response.getRequestId());
        assertEquals(90L, response.getData().get("id"));
        assertEquals(42L, response.getData().get("sequence"));
        assertEquals(1L, response.getData().get("senderId"));
        assertEquals(42L, call("MESSAGE_CLEAR", Map.of("conversationId", 10)).getData().get("clearedThroughSequence"));
        assertEquals(false, call("MESSAGES", Map.of("conversationId", 10)).getData().get("more"));
        assertError("FORBIDDEN", call("MESSAGE_SEND", Map.of("conversationId", 11, "content", "Hi")));
    }

    @Test void routesPresenceAndRejectsRevokedTokensAndUnknownRequests() throws Exception {
        assertTrue(call("PRESENCE_HEARTBEAT", null).isSuccess());
        assertTrue(presence.isOnline(1));
        assertTrue(call("PRESENCE_OFFLINE", null).isSuccess());
        assertFalse(presence.isOnline(1));
        sessions.invalidateSession(token);
        assertError("UNAUTHORIZED", call("PRESENCE_OFFLINE", null));
        assertError("UNAUTHORIZED", call("PRESENCE_HEARTBEAT", null));
        assertError("UNAUTHORIZED", call("CONVERSATIONS", null));
        assertError("UNAUTHORIZED", call("FRIEND_SEND", Map.of("targetId", 2)));
        assertError("INVALID_REQUEST_TYPE", call("UNKNOWN", null));
        assertError("INVALID_REQUEST_TYPE", call(null, null));
        assertEquals("INVALID_REQUEST", router.handle(null).getErrorCode());
        assertError("VALIDATION_ERROR", call("LOGIN", null));
    }

    private ApiResponse call(String type, Map<String, Object> payload) {
        return router.handle(new ApiRequest("request-25", type, token, payload));
    }

    private void assertError(String code, ApiResponse response) {
        assertFalse(response.isSuccess());
        assertEquals("request-25", response.getRequestId());
        assertEquals(code, response.getErrorCode());
    }
}
