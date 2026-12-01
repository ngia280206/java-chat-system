package com.chatsystem.shared.network;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.chatsystem.shared.remote.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClientSyncServiceTest {
    private final RemoteTestClient client = new RemoteTestClient();
    private final AtomicReference<String> token = new AtomicReference<>("session-a");
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.EPOCH);
    private final Clock clock = new Clock() {
        public ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now.get(), zone); }
        public Instant instant() { return now.get(); }
    };
    private final RemoteSocialService social = new RemoteSocialService(client, token::get, Runnable::run);
    private final RemoteChatService chat = new RemoteChatService(client, token::get, social, Runnable::run);
    private final RemoteGroupService groups = new RemoteGroupService(client, token::get, Runnable::run, social, chat);

    private ClientSyncService sync() {
        return new ClientSyncService(client, token::get, social, chat, groups, Runnable::run, clock,
                Duration.ofMillis(10), Duration.ofSeconds(5));
    }

    private Map<String, Object> response(String type) {
        if (type.equals("SOCIAL_STATE")) return Map.of("users", List.of(), "friendIds", List.of(),
                "discoverableIds", List.of(), "blockedIds", List.of(), "incomingRequests", List.of(), "outgoingRequests", List.of());
        if (type.equals("CONVERSATIONS")) return Map.of("conversations", List.of());
        return Map.of();
    }

    @Test void transientFailureRetriesAndFixedDelayNeverOverlapsSyncCycles() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maximum = new AtomicInteger();
        CountDownLatch recovered = new CountDownLatch(2);
        client.handler = request -> {
            if (request.getType().equals("SOCIAL_STATE")) {
                maximum.accumulateAndGet(active.incrementAndGet(), Math::max);
                try {
                    if (attempts.incrementAndGet() == 1) throw new IOException("Temporary network error");
                    recovered.countDown();
                } finally { active.decrementAndGet(); }
            }
            return response(request.getType());
        };
        try (ClientSyncService sync = sync()) {
            sync.start(); sync.start();
            assertTrue(recovered.await(5, TimeUnit.SECONDS));
            assertEquals(1, maximum.get());
            sync.stop();
            assertFalse(sync.isRunning());
            assertTrue(chat.getConversations().isEmpty());
            assertTrue(social.getFriends().isEmpty());
        }
    }

    @Test void heartbeatUsesClockAndStopSendsOfflineForTheCapturedSession() throws Exception {
        CountDownLatch cycles = new CountDownLatch(2);
        CountDownLatch nextHeartbeat = new CountDownLatch(2);
        CountDownLatch offline = new CountDownLatch(1);
        AtomicInteger heartbeats = new AtomicInteger();
        client.handler = request -> {
            if (request.getType().equals("SOCIAL_STATE")) cycles.countDown();
            if (request.getType().equals("PRESENCE_HEARTBEAT")) { heartbeats.incrementAndGet(); nextHeartbeat.countDown(); }
            if (request.getType().equals("PRESENCE_OFFLINE")) {
                assertEquals("session-a", request.getToken()); offline.countDown();
            }
            return response(request.getType());
        };
        try (ClientSyncService sync = sync()) {
            sync.start();
            assertTrue(cycles.await(5, TimeUnit.SECONDS));
            assertEquals(1, heartbeats.get());
            now.set(Instant.EPOCH.plusSeconds(5));
            assertTrue(nextHeartbeat.await(5, TimeUnit.SECONDS));
            sync.stop();
            assertTrue(offline.await(5, TimeUnit.SECONDS));
        }
    }

    @Test void unauthorizedResponseStopsSyncAndReturnsTheExpiredToken() throws Exception {
        CountDownLatch expired = new CountDownLatch(1);
        client.handler = request -> {
            if (request.getType().equals("PRESENCE_HEARTBEAT")) throw new RemoteService.RemoteException("UNAUTHORIZED", "Expired");
            return response(request.getType());
        };
        try (ClientSyncService sync = sync()) {
            sync.onUnauthorized(value -> { assertEquals("session-a", value); token.set(null); expired.countDown(); });
            sync.start();
            assertTrue(expired.await(5, TimeUnit.SECONDS));
            assertFalse(sync.isRunning());
            assertTrue(social.getFriends().isEmpty());
        }
    }

    @Test void queuedPublicationsDoNotRestoreDataAfterStop() throws Exception {
        var pending = new java.util.concurrent.ConcurrentLinkedQueue<Runnable>();
        var delayedSocial = new RemoteSocialService(client, token::get, pending::add);
        var delayedChat = new RemoteChatService(client, token::get, delayedSocial, pending::add);
        var delayedGroups = new RemoteGroupService(client, token::get, pending::add, delayedSocial, delayedChat);
        CountDownLatch loaded = new CountDownLatch(1);
        client.handler = request -> {
            if (request.getType().equals("CONVERSATIONS")) loaded.countDown();
            if (request.getType().equals("SOCIAL_STATE")) return Map.of("users", List.of(RemoteTestClient.user(2, "Friend", true)),
                    "friendIds", List.of(2), "discoverableIds", List.of(2), "blockedIds", List.of(),
                    "incomingRequests", List.of(), "outgoingRequests", List.of());
            return response(request.getType());
        };
        try (ClientSyncService sync = new ClientSyncService(client, token::get, delayedSocial, delayedChat, delayedGroups,
                pending::add, clock, Duration.ofMillis(10), Duration.ofSeconds(5))) {
            sync.start();
            assertTrue(loaded.await(5, TimeUnit.SECONDS));
            sync.stop();
            Runnable update;
            while ((update = pending.poll()) != null) update.run();
            assertTrue(delayedSocial.getFriends().isEmpty());
            assertTrue(delayedChat.getConversations().isEmpty());
        }
    }
}
