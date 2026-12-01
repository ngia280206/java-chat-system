package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.shared.protocol.ApiResponse;

public final class RemoteTestClient extends ApiClient {
    public interface Handler { Map<String, Object> handle(ApiRequest request) throws IOException; }
    public final List<ApiRequest> requests = new CopyOnWriteArrayList<>();
    public volatile Handler handler = request -> Map.of();
    public RemoteTestClient() { super("localhost", 0); }
    @Override public ApiClient fork() { return this; }
    @Override public ApiResponse send(ApiRequest request) throws IOException {
        requests.add(request);
        return new ApiResponse(request.getRequestId(), true, handler.handle(request), null, null);
    }
    public static Map<String, Object> user(long id, String name, boolean online) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id); data.put("email", "user" + id + "@example.com"); data.put("username", "user" + id);
        data.put("fullName", name); data.put("status", "ACTIVE"); data.put("createdAt", "2026-01-01T00:00:00Z");
        data.put("online", online); data.put("address", null); data.put("dateOfBirth", null); data.put("gender", null);
        return data;
    }
    public static Map<String, Object> conversation(long id, String type) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id); data.put("type", type); data.put("createdBy", 1); data.put("createdAt", "2026-01-01T00:00:00Z");
        data.put("name", "GROUP".equals(type) ? "Study group" : ""); data.put("description", null);
        data.put("lastMessagePreview", "Hi"); data.put("lastMessageAt", "2026-01-01T00:00:01Z");
        data.put("peer", "DIRECT".equals(type) ? user(2, "Peer", false) : null);
        return data;
    }
    public static Map<String, Object> message(long sequence, long sender) {
        return Map.of("id", sequence, "conversationId", 10, "sequence", sequence, "senderId", sender,
                "content", "Message " + sequence, "sentAt", "2026-01-01T00:00:01Z");
    }
}
