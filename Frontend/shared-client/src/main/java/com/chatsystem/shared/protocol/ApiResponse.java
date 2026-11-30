package com.chatsystem.shared.protocol;

import java.util.Map;

public class ApiResponse {
    private String requestId;
    private boolean success;
    private Map<String, Object> data;
    private String errorCode;
    private String message;

    @java.beans.ConstructorProperties({
        "requestId", "success", "data", "errorCode", "message"
    })
    public ApiResponse(String requestId, boolean success, Map<String, Object> data, String errorCode, String message) {
        this.requestId = requestId;
        this.success = success;
        this.data = data;
        this.errorCode = errorCode;
        this.message = message;
    }

    public String getRequestId() {
        return requestId;
    }

    public boolean isSuccess() {
        return success;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getMessage() {
        return message;
    }
}
