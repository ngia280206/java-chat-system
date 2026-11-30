package com.chatsystem.backend.protocol;

import java.util.Map;

public class ApiRequest {
    private final String requestId;
    private final String type;
    private final String token;
    private final Map<String, Object> payload;
    @java.beans.ConstructorProperties({"requestId", "type", "token", "payload"})
    public ApiRequest(String requestId, String type, String token, Map<String, Object> payload) {
        this.requestId = requestId;
        this.type = type;
        this.token = token;
        this.payload = payload;
    }
    public String getRequestId() {
        return requestId;
    }
    public String getType() {
        return type;
    }
    public String getToken() {
        return token;
    }
    public Map<String, Object> getPayload() {
        return payload;
    }
}
