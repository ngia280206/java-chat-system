package com.chatsystem.shared.remote;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RemoteEntityServiceTest {
    private final RemoteTestClient client = new RemoteTestClient();
    private final RemoteSocialService social = new RemoteSocialService(client, () -> "session", Runnable::run);
    private final RemoteEntityService entities = new RemoteEntityService(client, () -> "session", Runnable::run, () -> 2, social);
    private final RemoteChatService chat = new RemoteChatService(client, () -> "session", social, Runnable::run, () -> 2, null, entities);
    private final Map<String, Object> entity = Map.of("id", 8L, "identifier", "support", "displayName", "Support",
            "enabled", true, "available", true);

    @Test void representativeUsesEntityEndpointsAndLosesCachedHistoryOnTransfer() throws Exception {
        var assigned = thread("ASSIGNED", 2L);
        var transferred = thread("ASSIGNED", 3L);
        var reply = Map.<String, Object>of("id", 50L, "conversationId", 40L, "senderId", 2L, "sequence", 1L,
                "content", "Support response", "sentAt", "2026-01-01T00:00:00Z", "onBehalfOfEntityId", 8L);
        var handedOver = new AtomicBoolean();
        client.handler = request -> switch (request.getType()) {
            case "CONVERSATIONS" -> Map.of("conversations", List.of(RemoteTestClient.conversation(10, "DIRECT")));
            case "ENTITY_STATE" -> Map.of("entities", List.of(entity), "representedEntities", List.of(entity),
                    "responders", List.of(Map.of("entityId", 8L, "userId", 3L, "displayName", "Next", "onDuty", true, "online", true)),
                    "conversations", request.getPayload().containsKey("actingEntityId") && !handedOver.get()
                            ? List.of(assigned) : List.of());
            case "ENTITY_MESSAGES" -> {
                assertEquals(8L, request.getPayload().get("actingEntityId"));
                assertEquals(40L, request.getPayload().get("threadId"));
                assertFalse(request.getPayload().containsKey("conversationId"));
                yield Map.of("messages", List.of(reply), "more", false);
            }
            case "ENTITY_READ" -> {
                assertEquals(1L, request.getPayload().get("throughSequence"));
                yield Map.of();
            }
            case "ENTITY_SEND" -> reply;
            case "ENTITY_TRANSFER" -> {
                assertEquals(3L, request.getPayload().get("targetUserId"));
                handedOver.set(true);
                yield transferred;
            }
            default -> throw new AssertionError(request.getType());
        };
        chat.refreshConversations();
        assertEquals(10L, chat.getConversations().get(0).getId());
        entities.scope().select(8L);
        assertTrue(chat.getConversations().isEmpty());
        chat.refreshConversations();
        var conversation = chat.getConversations().get(0);
        assertEquals("Customer · Support", chat.titleOf(conversation));
        assertTrue(chat.selectConversation(40L).isSuccess());
        var history = chat.getMessages(40L);
        assertEquals(8L, history.get(0).getOnBehalfOfEntityId());
        assertTrue(chat.sendMessage(40L, "Support response").isSuccess());
        assertTrue(entities.transfer(40L, 3L).isSuccess());
        assertTrue(chat.getConversations().isEmpty());
        assertTrue(history.isEmpty());
        assertNull(chat.getSelectedConversation());
    }

    @Test void requesterOpensResolvedThreadAndSendsWithoutActingIdentity() throws Exception {
        var status = new AtomicReference<>("RESOLVED");
        List<Map<String, Object>> history = new ArrayList<>();
        client.handler = request -> switch (request.getType()) {
            case "CONVERSATIONS" -> Map.of("conversations", List.of());
            case "ENTITY_STATE" -> Map.of("entities", List.of(entity), "representedEntities", List.of(),
                    "responders", List.of(), "conversations", List.of(thread(status.get(), null)));
            case "ENTITY_OPEN" -> thread(status.get(), null);
            case "ENTITY_SEND" -> {
                assertFalse(request.getPayload().containsKey("actingEntityId"));
                status.set("QUEUED");
                history.add(Map.of("id", 51L, "conversationId", 40L, "senderId", 1L, "sequence", 1L,
                        "content", "Follow-up", "sentAt", "2026-01-01T00:00:00Z"));
                yield history.get(0);
            }
            case "ENTITY_MESSAGES" -> Map.of("messages", history, "more", false);
            case "ENTITY_SEARCH" -> Map.of("messages", history);
            case "ENTITY_HIDE" -> {
                assertEquals(List.of(51L), request.getPayload().get("messageIds"));
                yield Map.of();
            }
            case "ENTITY_CLEAR" -> Map.of("clearedThroughSequence", 1);
            default -> throw new AssertionError(request.getType());
        };
        var requester = new RemoteEntityService(client, () -> "session", Runnable::run, () -> 1, social);
        var requesterChat = new RemoteChatService(client, () -> "session", social, Runnable::run, () -> 1, null, requester);
        requesterChat.refreshConversations();
        assertEquals(40L, requester.open(8L).value().orElseThrow().getId());
        var thread = requesterChat.getConversations().get(0);
        assertEquals("RESOLVED", thread.getAssignmentStatus());
        assertTrue(requester.canReply(thread));
        assertTrue(requesterChat.sendMessage(thread.getId(), "Follow-up").isSuccess());
        assertEquals("QUEUED", thread.getAssignmentStatus());
        assertEquals(40L, thread.getId());
        assertEquals("Follow-up", requesterChat.searchMessages(thread.getId(), "follow").get(0).getContent());
        assertTrue(requesterChat.hideMessage(51L).isSuccess());
        assertTrue(requesterChat.clearHistory(40L).isSuccess());
        assertTrue(requesterChat.getMessages(40L).isEmpty());
    }

    private static Map<String, Object> thread(String status, Long responder) {
        var data = RemoteTestClient.conversation(40L, "ENTITY");
        data.put("name", "Support");
        data.put("entityId", 8L);
        data.put("requesterId", 1L);
        data.put("requesterDisplayName", "Customer");
        data.put("assignedResponderId", responder);
        data.put("queueOrder", 1L);
        data.put("assignmentStatus", status);
        return data;
    }
}
