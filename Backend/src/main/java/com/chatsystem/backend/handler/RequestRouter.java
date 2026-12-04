package com.chatsystem.backend.handler;

import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;

public class RequestRouter {
    private final AuthHandler auth;
    private final SocialHandler social;
    private final ChatHandler chat;
    private final PresenceHandler presence;

    public RequestRouter(AuthHandler auth, SocialHandler social, ChatHandler chat, PresenceHandler presence) {
        this.auth = auth;
        this.social = social;
        this.chat = chat;
        this.presence = presence;
    }

    public ApiResponse handle(ApiRequest request) {
        if (request == null) {
            return new ApiResponse(null, false, null, "INVALID_REQUEST", "Request must be a JSON object.");
        }
        String type = request.getType();
        if (type == null || type.isBlank()) {
            return new ApiResponse(request.getRequestId(), false, null, "INVALID_REQUEST_TYPE", "Thiếu loại yêu cầu.");
        }
        switch (type) {
            case "LOGIN":
            case "ADMIN_LOGIN":
            case "LOGOUT":
            case "REGISTER":
            case "UPDATE_PROFILE":
            case "CHANGE_PASSWORD":
            case "REQUEST_PASSWORD_RESET":
            case "APP_OPEN":
                return auth.handle(request);
            case "SOCIAL_STATE":
            case "FRIEND_SEND":
            case "FRIEND_ACCEPT":
            case "FRIEND_REJECT":
            case "FRIEND_CANCEL":
            case "FRIEND_REMOVE":
            case "BLOCK_USER":
            case "UNBLOCK_USER":
                return social.handle(request);
            case "CONVERSATIONS":
            case "DEVICE_REGISTER":
            case "DEVICE_VERIFY":
            case "DEVICE_LIST":
            case "DIRECT_OPEN":
            case "MESSAGES":
            case "MESSAGE_SEND":
            case "MESSAGE_SEND_ENCRYPTED":
            case "MESSAGE_SEARCH":
            case "MESSAGE_HIDE":
            case "MESSAGE_HIDE_MANY":
            case "MESSAGE_CLEAR":
            case "GROUP_CREATE":
            case "GROUP_MEMBERS":
            case "GROUP_UPDATE":
            case "GROUP_ROLE":
            case "GROUP_ADD_MEMBER":
            case "GROUP_REMOVE_MEMBER":
            case "GROUP_ROTATE_KEY":
            case "GROUP_KEY_GET":
            case "GROUP_KEY_VERSION":
                return chat.handle(request);
            case "PRESENCE_HEARTBEAT":
            case "PRESENCE_OFFLINE":
                return presence.handle(request);
            default:
                return new ApiResponse(request.getRequestId(), false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
        }
    }
}
