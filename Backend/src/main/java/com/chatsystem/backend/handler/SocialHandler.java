package com.chatsystem.backend.handler;

import java.util.Map;

import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.SocialService;

public class SocialHandler {
    private final SocialService social;

    public SocialHandler(SocialService social) {
        this.social = social;
    }

    public ApiResponse handle(ApiRequest request) {
        String requestId = request.getRequestId();
        String type = request.getType();
        if (type == null || type.isBlank()) {
            return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Thiếu loại yêu cầu.");
        }
        String token = request.getToken();
        Map<String, Object> payload = request.getPayload() == null ? Map.of() : request.getPayload();
        try {
            Map<String, Object> data = Map.of();
            switch (type) {
                case "SOCIAL_STATE":
                    data = social.getState(token);
                    break;
                case "FRIEND_SEND":
                    data = social.sendRequest(token, HandlerSupport.id(payload, "targetId")).toMap();
                    break;
                case "FRIEND_ACCEPT":
                    social.acceptRequest(token, HandlerSupport.id(payload, "requestId"));
                    break;
                case "FRIEND_REJECT":
                    social.rejectRequest(token, HandlerSupport.id(payload, "requestId"));
                    break;
                case "FRIEND_CANCEL":
                    social.cancelRequest(token, HandlerSupport.id(payload, "requestId"));
                    break;
                case "FRIEND_REMOVE":
                    social.removeFriend(token, HandlerSupport.id(payload, "targetId"));
                    break;
                case "BLOCK_USER":
                    social.blockUser(token, HandlerSupport.id(payload, "targetId"));
                    break;
                case "UNBLOCK_USER":
                    social.unblockUser(token, HandlerSupport.id(payload, "targetId"));
                    break;
                default:
                    return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
            }
            return new ApiResponse(requestId, true, data, null, null);
        } catch (Exception e) {
            return HandlerSupport.failure(requestId, e);
        }
    }
}
