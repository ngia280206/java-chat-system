package com.chatsystem.admin;

import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.*;
import com.chatsystem.shared.remote.RemoteAuthService;
import java.util.Map;

public final class TestContexts {
    public static AdminApplicationContext create() {
        var auth = new RemoteAuthService(new ApiClient("localhost", 0) {
            @Override public ApiResponse send(ApiRequest request) {
                var user = Map.of("id", 1, "email", "admin@example.com", "username", "admin",
                        "fullName", "Administrator", "role", "ADMIN", "status", "ACTIVE", "createdAt", "2026-01-01T00:00:00Z");
                return new ApiResponse(request.getRequestId(), true, Map.of("token", "test", "user", user), null, null);
            }
        });
        auth.login("admin@example.com", "test", false);
        return new AdminApplicationContext(auth);
    }
}
