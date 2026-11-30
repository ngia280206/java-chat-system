package com.chatsystem.shared.protocol;

import java.util.Map;

public class ApiRequest {
    private String requestId;
    private String type;
    private String token;
    private Map<String, Object> payload;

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
