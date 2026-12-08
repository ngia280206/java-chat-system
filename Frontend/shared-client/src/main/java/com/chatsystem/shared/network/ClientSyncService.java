package com.chatsystem.shared.network;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.protocol.ApiResponse;
import com.chatsystem.shared.remote.RemoteChatService;
import com.chatsystem.shared.remote.RemoteGroupService;
import com.chatsystem.shared.remote.RemoteService.RemoteException;
import com.chatsystem.shared.remote.RemoteSocialService;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;

public final class ClientSyncService implements AutoCloseable {
    private final ApiClient client;
    private final ApiClient presenceClient;
    private final Supplier<String> token;
    private final RemoteSocialService social;
    private final RemoteChatService chat;
    private final RemoteGroupService groups;
    private final Consumer<Runnable> publish;
    private final Clock clock;
    private final Duration interval;
    private final Duration heartbeatInterval;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(action -> {
        Thread thread = new Thread(action, "client-sync"); thread.setDaemon(true); return thread;
    });
    private final ReadOnlyStringWrapper status = new ReadOnlyStringWrapper("");
    private Consumer<String> unauthorized = ignored -> { };
    private ScheduledFuture<?> scheduled;
    private volatile String activeToken;
    private volatile long generation;
    private volatile boolean closed;
    private volatile Thread offlineThread;
    private Instant lastHeartbeat;

    public ClientSyncService(ApiClient client, Supplier<String> token, RemoteSocialService social,
                              RemoteChatService chat, RemoteGroupService groups) {
        this(client, token, social, chat, groups, AccountTasks::publish, Clock.systemUTC(),
                Duration.ofSeconds(1), Duration.ofSeconds(5));
    }

    public ClientSyncService(ApiClient client, Supplier<String> token, RemoteSocialService social,
                              RemoteChatService chat, RemoteGroupService groups, Consumer<Runnable> publish,
                              Clock clock, Duration interval, Duration heartbeatInterval) {
        this.client = client; this.presenceClient = client.fork(); this.token = token;
        this.social = social; this.chat = chat; this.groups = groups; this.publish = publish;
        this.clock = clock; this.interval = interval; this.heartbeatInterval = heartbeatInterval;
        if (interval.isNegative() || interval.isZero() || heartbeatInterval.isNegative() || heartbeatInterval.isZero())
            throw new IllegalArgumentException("Sync intervals must be positive.");
    }

    public void onUnauthorized(Consumer<String> handler) { unauthorized = Objects.requireNonNull(handler); }
    public ReadOnlyStringProperty statusProperty() { return status.getReadOnlyProperty(); }
    public boolean isRunning() { return activeToken != null && !closed; }

    public synchronized void start() {
        if (closed) throw new IllegalStateException("Sync service is closed");
        String next = token.get();
        if (next == null || next.isBlank()) return;
        if (Objects.equals(activeToken, next) && scheduled != null && !scheduled.isCancelled()) return;
        stop();
        activeToken = next;
        long revision = ++generation;
        lastHeartbeat = null;
        publish.accept(() -> { if (running(revision, next)) status.set("Đang tải dữ liệu…"); });
        scheduled = scheduler.scheduleWithFixedDelay(() -> syncOnce(revision, next), 0,
                Math.max(1, interval.toMillis()), TimeUnit.MILLISECONDS);
    }

    private boolean running(long revision, String expected) {
        return !closed && generation == revision && Objects.equals(activeToken, expected) && Objects.equals(token.get(), expected);
    }

    private void syncOnce(long revision, String expected) {
        if (!running(revision, expected)) return;
        try {
            Instant now = clock.instant();
            if (lastHeartbeat == null || !lastHeartbeat.plus(heartbeatInterval).isAfter(now)) {
                ApiResponse response = presenceClient.send(new ApiRequest(UUID.randomUUID().toString(),
                        "PRESENCE_HEARTBEAT", expected, Map.of()));
                if (!response.isSuccess()) throw new RemoteException(response.getErrorCode(), response.getMessage());
                if (!running(revision, expected)) return;
                lastHeartbeat = now;
            }
            if (!running(revision, expected)) return;
            social.withSession(expected, () -> { social.refresh(); return null; });
            if (!running(revision, expected)) return;
            chat.withSession(expected, () -> { chat.refresh(); return null; });
            if (!running(revision, expected)) return;
            groups.withSession(expected, () -> { groups.refreshCachedMembers(); return null; });
            publish.accept(() -> { if (running(revision, expected)) status.set(""); });
        } catch (RemoteException e) {
            if ("UNAUTHORIZED".equals(e.getCode())) {
                publish.accept(() -> {
                    if (!running(revision, expected)) return;
                    stop();
                    unauthorized.accept(expected);
                });
            } else report(revision, expected, e.getMessage());
        } catch (IOException | RuntimeException e) {
            report(revision, expected, "Mất kết nối. Đang thử đồng bộ lại…");
        }
    }

    private void report(long revision, String expected, String message) {
        publish.accept(() -> { if (running(revision, expected)) status.set(message); });
    }

    public synchronized void stop() {
        String previous = activeToken;
        activeToken = null;
        generation++;
        if (scheduled != null) scheduled.cancel(false);
        scheduled = null;
        social.clear(); chat.clear(); groups.clear();
        publish.accept(() -> { if (activeToken == null) status.set(""); });
        if (previous != null) {
            Thread offline = new Thread(() -> {
                try {
                    synchronized (presenceClient) {
                        if (Objects.equals(activeToken, previous)) return;
                        presenceClient.send(new ApiRequest(UUID.randomUUID().toString(), "PRESENCE_OFFLINE", previous, Map.of()));
                    }
                }
                catch (IOException ignored) { }
            }, "presence-offline");
            offlineThread = offline;
            offline.setDaemon(true); offline.start();
        }
    }

    @Override public void close() {
        if (closed) return;
        stop();
        closed = true;
        social.close(); chat.close(); groups.close();
        client.cancelPending();
        scheduler.shutdownNow();
        Thread offline = offlineThread;
        if (offline != null) {
            try { offline.join(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        presenceClient.cancelPending();
    }
}
