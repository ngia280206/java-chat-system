package com.chatsystem.backend.repository;

import com.chatsystem.backend.handler.AdminHandler;
import com.chatsystem.backend.handler.EntityHandler;
import com.chatsystem.backend.handler.PresenceHandler;
import com.chatsystem.backend.handler.RequestRouter;
import com.chatsystem.backend.model.SystemRole;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.AdminService;
import com.chatsystem.backend.service.EntityService;
import com.chatsystem.backend.service.PresenceService;
import com.chatsystem.backend.service.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EntityApiIntegrationTest extends SocialChatRepositoryFixture {
    private RequestRouter router;
    private String adminToken;
    private String requesterToken;
    private String firstResponderToken;
    private String secondResponderToken;
    private long entityId;

    @BeforeEach void configureRouter() throws Exception {
        SessionService sessions = new SessionService(users);
        PresenceService presence = new PresenceService(sessions, Clock.systemUTC(), Duration.ofSeconds(30));
        EntityService entities = new EntityService(repositoryFactory, new EntityRepository(repositoryFactory),
                new EntityThreadRepository(repositoryFactory), new EntityMessageRepository(repositoryFactory),
                sessions, presence);
        AdminService admin = new AdminService(new AdminRepository(repositoryFactory), users,
                new StatisticsRepository(repositoryFactory), sessions, entities);
        router = new RequestRouter(null, null, null, new PresenceHandler(presence, sessions, entities),
                new AdminHandler(admin), null, null, new EntityHandler(entities));

        String username = "admin_" + UUID.randomUUID().toString().replace("-", "");
        long adminId = users.create(username, username + "@example.com", "integration-test-hash-1",
                "Entity Admin", null, null, null, SystemRole.ADMIN).getId();
        adminToken = sessions.createSessionToken(adminId);
        requesterToken = sessions.createSessionToken(first);
        firstResponderToken = sessions.createSessionToken(second);
        secondResponderToken = sessions.createSessionToken(outsider);

        Map<String, Object> profile = Map.of("identifier", "support_" + username, "displayName", "Support", "enabled", true);
        assertEquals("FORBIDDEN", request(requesterToken, "ENTITY_SAVE", profile).getErrorCode());
        entityId = id(call(adminToken, "ENTITY_SAVE", profile));
        for (long responder : List.of(second, outsider)) {
            call(adminToken, "ENTITY_MEMBER_SET", Map.of("entityId", entityId, "userId", responder, "present", true));
        }
    }

    @Test void routesHandoverAndReopensOnlyWhenTheRequesterSends() {
        call(firstResponderToken, "ENTITY_DUTY_SET", Map.of("entityId", entityId, "onDuty", true));
        call(secondResponderToken, "ENTITY_DUTY_SET", Map.of("entityId", entityId, "onDuty", true));
        var opened = call(requesterToken, "ENTITY_OPEN", Map.of("entityId", entityId));
        long threadId = id(opened);
        assertEquals("QUEUED", opened.get("assignmentStatus"));
        call(requesterToken, "ENTITY_SEND", Map.of("threadId", threadId, "content", "First request", "senderId", outsider));
        call(firstResponderToken, "PRESENCE_HEARTBEAT", Map.of());
        call(secondResponderToken, "PRESENCE_HEARTBEAT", Map.of());

        var firstScope = Map.<String, Object>of("actingEntityId", entityId);
        var firstInbox = records(call(firstResponderToken, "ENTITY_STATE", firstScope), "conversations");
        assertEquals(second, firstInbox.get(0).get("assignedResponderId"));
        var reply = call(firstResponderToken, "ENTITY_SEND",
                Map.of("threadId", threadId, "actingEntityId", entityId, "content", "Reply"));
        assertEquals(second, reply.get("senderId"));
        assertEquals(entityId, reply.get("onBehalfOfEntityId"));

        call(firstResponderToken, "ENTITY_TRANSFER",
                Map.of("threadId", threadId, "actingEntityId", entityId, "targetUserId", outsider));
        var scopedThread = Map.<String, Object>of("threadId", threadId, "actingEntityId", entityId);
        assertEquals("FORBIDDEN", request(firstResponderToken, "ENTITY_MESSAGES", scopedThread).getErrorCode());
        assertEquals("FORBIDDEN", request(firstResponderToken, "ENTITY_RESOLVE", scopedThread).getErrorCode());
        assertEquals("FORBIDDEN", request(adminToken, "ENTITY_MESSAGES", Map.of("threadId", threadId)).getErrorCode());
        assertEquals(2, records(call(secondResponderToken, "ENTITY_MESSAGES", scopedThread), "messages").size());
        call(secondResponderToken, "ENTITY_RESOLVE", scopedThread);

        var resolved = call(requesterToken, "ENTITY_OPEN", Map.of("entityId", entityId));
        assertEquals(threadId, id(resolved));
        assertEquals("RESOLVED", resolved.get("assignmentStatus"));
        assertEquals("VALIDATION_ERROR", request(requesterToken, "ENTITY_SEND",
                Map.of("threadId", threadId, "content", "   ")).getErrorCode());
        assertEquals("RESOLVED", call(requesterToken, "ENTITY_OPEN", Map.of("entityId", entityId)).get("assignmentStatus"));

        call(firstResponderToken, "PRESENCE_OFFLINE", Map.of());
        call(secondResponderToken, "PRESENCE_OFFLINE", Map.of());
        var followup = call(requesterToken, "ENTITY_SEND", Map.of("threadId", threadId, "content", "Follow-up"));
        assertEquals(3L, followup.get("sequence"));
        var queued = call(requesterToken, "ENTITY_OPEN", Map.of("entityId", entityId));
        assertEquals(threadId, id(queued));
        assertEquals("QUEUED", queued.get("assignmentStatus"));
        assertNull(queued.get("assignedResponderId"));
        assertTrue((Long) queued.get("queueOrder") > (Long) resolved.get("queueOrder"));
        assertEquals(3, records(call(requesterToken, "ENTITY_MESSAGES", Map.of("threadId", threadId)), "messages").size());
    }

    @Test void assignsByLoadAndAdminLockRequeuesImmediately() {
        call(firstResponderToken, "ENTITY_DUTY_SET", Map.of("entityId", entityId, "onDuty", true));
        call(secondResponderToken, "ENTITY_DUTY_SET", Map.of("entityId", entityId, "onDuty", true));
        call(firstResponderToken, "PRESENCE_HEARTBEAT", Map.of());
        call(secondResponderToken, "PRESENCE_HEARTBEAT", Map.of());
        var initial = call(requesterToken, "ENTITY_OPEN", Map.of("entityId", entityId));
        var next = call(firstResponderToken, "ENTITY_OPEN", Map.of("entityId", entityId));
        assertEquals(second, initial.get("assignedResponderId"));
        assertEquals(outsider, next.get("assignedResponderId"));

        assertEquals("VALIDATION_ERROR", request(adminToken, "ADMIN_USER_LOCK",
                Map.of("userId", second, "locked", true)).getErrorCode());
        call(adminToken, "ADMIN_USER_LOCK", Map.of("userId", second, "locked", true, "reason", "Test restriction"));
        assertEquals("UNAUTHORIZED", request(firstResponderToken, "ENTITY_STATE", Map.of()).getErrorCode());
        var reassigned = call(requesterToken, "ENTITY_OPEN", Map.of("entityId", entityId));
        assertEquals(id(initial), id(reassigned));
        assertEquals(outsider, reassigned.get("assignedResponderId"));
    }

    private ApiResponse request(String token, String type, Map<String, Object> payload) {
        return router.handle(new ApiRequest("entity-test", type, token, payload));
    }

    private Map<String, Object> call(String token, String type, Map<String, Object> payload) {
        ApiResponse response = request(token, type, payload);
        assertTrue(response.isSuccess(), () -> type + " failed: " + response.getErrorCode() + " " + response.getMessage());
        return response.getData();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> records(Map<String, Object> result, String key) {
        return (List<Map<String, Object>>) result.get(key);
    }
}
