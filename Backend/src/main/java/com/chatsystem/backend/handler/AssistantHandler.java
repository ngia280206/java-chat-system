package com.chatsystem.backend.handler;

import java.io.IOException;
import java.net.http.HttpTimeoutException;
import java.util.Map;

import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.AssistantService;

public class AssistantHandler {
    private final AssistantService assistant;

    public AssistantHandler(AssistantService assistant) {
        this.assistant = assistant;
    }

    public ApiResponse handle(ApiRequest request) {
        String requestId = request.getRequestId();
        String type = request.getType();
        if (!"ASSIST_DRAFT".equals(type)) {
            return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
        }
        Map<String, Object> payload = request.getPayload() == null ? Map.of() : request.getPayload();
        try {
            String text = assistant.suggest(request.getToken(), HandlerSupport.text(payload, "mode"), HandlerSupport.text(payload, "text"));
            return new ApiResponse(requestId, true, Map.of("text", text), null, null);
        } catch (HttpTimeoutException timeout) {
            return new ApiResponse(requestId, false, null, "ASSISTANT_TIMEOUT", "Dịch vụ trợ lý phản hồi quá chậm. Hãy thử lại.");
        } catch (IOException unavailable) {
            return new ApiResponse(requestId, false, null, "ASSISTANT_UNAVAILABLE", unavailable.getMessage());
        } catch (Exception failure) {
            return HandlerSupport.failure(requestId, type, failure);
        }
    }
}
