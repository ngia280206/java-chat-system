package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.chatsystem.shared.protocol.ApiRequest;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RemoteChatServiceTest {
    private final RemoteTestClient client = new RemoteTestClient();
    private final AtomicReference<String> token = new AtomicReference<>("session-a");
    private final RemoteSocialService social = new RemoteSocialService(client, token::get, Runnable::run);
    private final RemoteChatService chat = new RemoteChatService(client, token::get, social, Runnable::run, () -> 1L);
    private final List<Map<String, Object>> stored = new ArrayList<>();

    @Test void unchangedConversationPollDoesNotInvalidateRowsButNewPreviewDoes() throws Exception {
        client.handler = request -> Map.of("conversations", List.of(
                RemoteTestClient.conversation(10, "DIRECT"), RemoteTestClient.conversation(11, "GROUP")));
        chat.refreshConversations();
        var conversation = chat.getConversations().get(0);
        var updates = new java.util.concurrent.atomic.AtomicInteger();
        chat.getConversations().addListener((javafx.collections.ListChangeListener<com.chatsystem.shared.model.Conversation>) c -> updates.incrementAndGet());
        chat.refreshConversations();
        chat.refreshConversations();
        assertEquals(0, updates.get(), "Unchanged timestamps must not rebuild conversation graphics");
        client.handler = request -> {
            var changed = new HashMap<>(RemoteTestClient.conversation(10, "DIRECT"));
            changed.put("lastMessagePreview", "New reply");
            changed.put("lastMessageAt", "2026-01-01T00:00:02Z");
            return Map.of("conversations", List.of(changed));
        };
        chat.refreshConversations();
        assertSame(conversation, chat.getConversations().get(0));
        assertEquals("New reply", conversation.getLastMessagePreview());
        assertTrue(updates.get() > 0);
    }

    private Map<String, Object> reply(ApiRequest request) {
        if (request.getType().equals("CONVERSATIONS")) return Map.of("conversations", List.of(RemoteTestClient.conversation(10, "DIRECT")));
        if (request.getType().equals("MESSAGES")) {
            long after = ((Number) request.getPayload().getOrDefault("afterSequence", 0)).longValue();
            var remaining = stored.stream().filter(item -> ((Number) item.get("sequence")).longValue() > after).toList();
            return Map.of("messages", remaining.stream().limit(200).toList(), "more", remaining.size() > 200);
        }
        if (request.getType().equals("MESSAGE_SEND")) return RemoteTestClient.message(4, 1);
        if (request.getType().equals("MESSAGE_CLEAR")) return Map.of("clearedThroughSequence", 3);
        return Map.of();
    }

    @Test void pollsAllPagesWithoutDuplicatesAndSeparatesReadAndReceiveCursors() throws Exception {
        for (int index = 1; index <= 401; index++) stored.add(RemoteTestClient.message(index, index % 2 == 0 ? 1 : 2));
        client.handler = this::reply;
        chat.refresh();
        var conversation = chat.getConversations().get(0);
        var messages = chat.getMessages(10);
        assertEquals(401, messages.size());
        assertEquals(201, chat.getUnreadCount());
        assertEquals(1, messages.get(0).getSequence());
        chat.refresh();
        assertSame(conversation, chat.getConversations().get(0));
        assertSame(messages, chat.getMessages(10));
        assertEquals(401, messages.stream().map(com.chatsystem.shared.model.Message::getId).distinct().count());
        assertTrue(chat.selectConversation(10).isSuccess());
        assertEquals(0, chat.getUnreadCount());
        chat.clearSelection();
        stored.add(RemoteTestClient.message(402, 2));
        chat.refresh();
        assertTrue(chat.isUnread(10));
        assertEquals(1, chat.getUnreadCount());
    }

    @Test void ownSendDoesNotSkipAnEarlierIncomingMessageDuringNextPoll() throws Exception {
        stored.add(RemoteTestClient.message(1, 2));
        client.handler = this::reply;
        chat.refresh();
        stored.add(RemoteTestClient.message(2, 2));
        stored.add(RemoteTestClient.message(3, 2));
        stored.add(RemoteTestClient.message(4, 1));
        assertTrue(chat.sendMessage(10, "Hi").isSuccess());
        chat.refresh();
        assertEquals(List.of(1L, 2L, 3L, 4L), chat.getMessages(10).stream().map(com.chatsystem.shared.model.Message::getSequence).toList());
    }

    @Test void failedPageCanBeRetriedAndDelayedOldSessionCannotPublish() throws Exception {
        stored.add(RemoteTestClient.message(1, 2));
        client.handler = this::reply;
        chat.refresh();
        stored.add(RemoteTestClient.message(2, 2));
        client.handler = request -> {
            if (request.getType().equals("MESSAGES")) throw new IOException("Disconnected");
            return reply(request);
        };
        assertThrows(IOException.class, chat::refresh);
        client.handler = this::reply;
        chat.refresh();
        assertEquals(2, chat.getMessages(10).size());
        List<Runnable> pending = new ArrayList<>();
        var delayed = new RemoteChatService(client, token::get, social, pending::add);
        delayed.refresh();
        token.set("session-b");
        delayed.clear();
        pending.forEach(Runnable::run);
        assertTrue(delayed.getConversations().isEmpty());
        assertTrue(delayed.getMessages(10).isEmpty());
    }

    @Test void hiddenAndClearedMessagesAreNotRestoredByAnAlreadyFetchedPoll() throws Exception {
        for (int index = 1; index <= 3; index++) stored.add(RemoteTestClient.message(index, 2));
        client.handler = this::reply;
        chat.refresh();
        assertTrue(chat.hideMessage(2).isSuccess());
        assertEquals(List.of(1L, 3L), chat.getMessages(10).stream().map(com.chatsystem.shared.model.Message::getId).toList());
        assertTrue(chat.clearHistory(10).isSuccess());
        assertTrue(chat.getMessages(10).isEmpty());
        stored.add(RemoteTestClient.message(4, 2));
        chat.refresh();
        assertEquals(4, chat.getMessages(10).get(0).getSequence());
    }

    @Test void peerUsesSharedUserAndDoesNotOverwriteItsHeartbeatPresence() throws Exception {
        var peer = RemoteAuthService.mapUser(RemoteTestClient.user(2, "Real name", true));
        social.rememberUser(peer);
        client.handler = this::reply;
        chat.refresh();
        assertSame(peer, chat.directPeer(10).orElseThrow());
        assertEquals("Real name", chat.titleOf(chat.getConversations().get(0)));
        assertTrue(peer.isOnline());
    }

    @Test void groupCreationAndMemberDataUseTheSharedConversationAndUserCaches() throws Exception {
        var groups = new RemoteGroupService(client, token::get, Runnable::run, social, chat);
        client.handler = request -> {
            if (request.getType().equals("GROUP_CREATE")) {
                assertEquals(List.of(2L), request.getPayload().get("memberIds"));
                var data = new HashMap<>(RemoteTestClient.conversation(20, "GROUP"));
                data.put("description", "Mô tả"); return data;
            }
            if (request.getType().equals("GROUP_MEMBERS")) return Map.of("members", List.of(Map.of(
                    "conversationId", 20L, "userId", 2L, "role", "MEMBER", "joinedAt", "2026-01-01T00:00:00Z",
                    "user", RemoteTestClient.user(2, "Member name", false))));
            return reply(request);
        };
        var created = groups.createGroup("Study group", "Mô tả", List.of(2L));
        assertTrue(created.isSuccess());
        assertSame(created.value().orElseThrow(), groups.getGroups().get(0));
        assertEquals("Mô tả", groups.getGroups().get(0).getDescription());
        var members = groups.getMembers(20);
        groups.refreshMembers(20);
        assertSame(members, groups.getMembers(20));
        assertEquals("Member name", social.findUser(2).orElseThrow().getDisplayName());
        assertFalse(groups.updateGroup(20, "Edit", "").isSuccess());
        assertFalse(groups.supportsManagement());
    }
}
