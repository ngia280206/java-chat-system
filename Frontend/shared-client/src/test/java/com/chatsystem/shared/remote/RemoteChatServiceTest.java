package com.chatsystem.shared.remote;

import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.security.spec.MGF1ParameterSpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import com.chatsystem.shared.crypto.DeviceKeyStore;
import com.chatsystem.shared.crypto.GroupCryptoService;
import com.chatsystem.shared.protocol.ApiRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
            int limit = ((Number) request.getPayload().get("limit")).intValue();
            if (!request.getPayload().containsKey("afterSequence")) {
                long before = ((Number) request.getPayload().getOrDefault("beforeSequence", Long.MAX_VALUE)).longValue();
                var older = stored.stream().filter(item -> ((Number) item.get("sequence")).longValue() < before).toList();
                return Map.of("messages", older.subList(Math.max(0, older.size() - limit), older.size()),
                        "more", older.size() > limit);
            }
            long after = ((Number) request.getPayload().getOrDefault("afterSequence", 0)).longValue();
            var remaining = stored.stream().filter(item -> ((Number) item.get("sequence")).longValue() > after).toList();
            return Map.of("messages", remaining.stream().limit(limit).toList(), "more", remaining.size() > limit);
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

    @Test void encryptedGroupCreationAndMemberDataUseTheSharedCaches(@TempDir Path profile) throws Exception {
        var store = new DeviceKeyStore(profile);
        var creator = store.loadOrCreate(1);
        var member = store.loadOrCreate(2);
        String memberFingerprint = GroupCryptoService.fingerprint(member.getPublic());
        var devices = new RemoteDevices(store, (userId, deviceId, fingerprint) ->
                userId == 2 && deviceId == 22 && memberFingerprint.equals(fingerprint));
        devices.signedIn(token.get(), 1);
        var secureChat = new RemoteChatService(client, token::get, social, Runnable::run, () -> 1L, devices);
        var groups = new RemoteGroupService(client, token::get, Runnable::run, social, secureChat);
        var encoder = Base64.getEncoder();
        byte[] challenge = new byte[32];
        new SecureRandom().nextBytes(challenge);
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
        cipher.init(Cipher.ENCRYPT_MODE, creator.getPublic(), new OAEPParameterSpec(
                "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT));
        String encryptedChallenge = encoder.encodeToString(cipher.doFinal(challenge));
        var group = new HashMap<>(RemoteTestClient.conversation(20, "GROUP"));
        group.put("encryptionMode", "E2EE");
        group.put("description", "Mô tả");
        client.handler = request -> {
            var payload = request.getPayload();
            if (request.getType().equals("DEVICE_REGISTER")) {
                assertEquals(encoder.encodeToString(creator.getPublic().getEncoded()), payload.get("publicKey"));
                return Map.of("challengeId", "proof", "algorithm", "RSA-OAEP-256", "encryptedChallenge", encryptedChallenge);
            }
            if (request.getType().equals("DEVICE_VERIFY")) {
                assertEquals("proof", payload.get("challengeId"));
                assertEquals(encoder.encodeToString(challenge), payload.get("response"));
                return Map.of("deviceId", 11L);
            }
            if (request.getType().equals("DEVICE_LIST")) {
                assertEquals(Set.of(1L, 2L), Set.copyOf((List<?>) payload.get("userIds")));
                return Map.of("devices", List.of(
                        Map.of("userId", 1L, "deviceId", 11L, "publicKey", encoder.encodeToString(creator.getPublic().getEncoded())),
                        Map.of("userId", 2L, "deviceId", 22L, "publicKey", encoder.encodeToString(member.getPublic().getEncoded()))));
            }
            if (request.getType().equals("GROUP_CREATE")) {
                assertEquals(List.of(2L), payload.get("memberIds"));
                assertEquals("E2EE", payload.get("encryptionMode"));
                return group;
            }
            if (request.getType().equals("GROUP_MEMBERS")) return Map.of("members", List.of(Map.of(
                    "conversationId", 20L, "userId", 2L, "role", "MEMBER", "joinedAt", "2026-01-01T00:00:00Z",
                    "user", RemoteTestClient.user(2, "Member name", false))));
            if (request.getType().equals("GROUP_UPDATE")) {
                group.put("name", payload.get("name"));
                return Map.of();
            }
            if (request.getType().equals("CONVERSATIONS")) throw new IOException("Refresh disconnected after update");
            throw new AssertionError("Unexpected request " + request.getType());
        };
        var created = groups.createGroup("Study group", "Mô tả", List.of(2L));
        assertTrue(created.isSuccess());
        assertSame(created.value().orElseThrow(), groups.getGroups().get(0));
        assertSame(created.value().orElseThrow(), secureChat.getConversations().get(0));
        assertTrue(created.value().orElseThrow().isEncrypted());
        var create = client.requests.stream().filter(r -> r.getType().equals("GROUP_CREATE")).findFirst().orElseThrow();
        var envelopes = (List<?>) create.getPayload().get("envelopes");
        assertEquals(2, envelopes.size());
        var wrapped = new HashMap<Long, byte[]>();
        for (Object value : envelopes) {
            var envelope = (Map<?, ?>) value;
            wrapped.put((Long) envelope.get("deviceId"), Base64.getDecoder().decode((String) envelope.get("wrappedKey")));
        }
        assertEquals(Set.of(11L, 22L), wrapped.keySet());
        var crypto = new GroupCryptoService();
        assertArrayEquals(crypto.unwrapKey(wrapped.get(11L), creator.getPrivate()).getEncoded(),
                crypto.unwrapKey(wrapped.get(22L), member.getPrivate()).getEncoded());
        assertEquals("Mô tả", groups.getGroups().get(0).getDescription());
        var members = groups.getMembers(20);
        groups.refreshMembers(20);
        assertSame(members, groups.getMembers(20));
        assertEquals("Member name", social.findUser(2).orElseThrow().getDisplayName());
        assertTrue(groups.supportsManagement());
        assertTrue(groups.updateGroup(20, "Edit", "").isSuccess());
        assertEquals("Edit", group.get("name"));
        client.handler = request -> Map.of("conversations", List.of(group));
        secureChat.refreshConversations();
        assertEquals("Edit", created.value().orElseThrow().getName());
    }
}
