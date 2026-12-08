package com.chatsystem.backend.handler;

import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;

public class RequestRouter {
    private final AuthHandler auth;
    private final SocialHandler social;
    private final ChatHandler chat;
    private final PresenceHandler presence;
    private final AdminHandler admin;
    private final ReportHandler reports;
    private final AssistantHandler assistant;
    private final EntityHandler entities;

    public RequestRouter(AuthHandler auth, SocialHandler social, ChatHandler chat, PresenceHandler presence) {
        this(auth, social, chat, presence, null, null, null);
    }

    public RequestRouter(AuthHandler auth, SocialHandler social, ChatHandler chat, PresenceHandler presence,
                         AdminHandler admin, ReportHandler reports, AssistantHandler assistant) {
        this(auth, social, chat, presence, admin, reports, assistant, null);
    }

    public RequestRouter(AuthHandler auth, SocialHandler social, ChatHandler chat, PresenceHandler presence,
                         AdminHandler admin, ReportHandler reports, AssistantHandler assistant, EntityHandler entities) {
        this.auth = auth;
        this.social = social;
        this.chat = chat;
        this.presence = presence;
        this.admin = admin;
        this.reports = reports;
        this.assistant = assistant;
        this.entities = entities;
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
            case "ADMIN_USERS":
            case "ADMIN_USER_GET":
            case "ADMIN_USER_CREATE":
            case "ADMIN_USER_UPDATE":
            case "ADMIN_USER_DELETE":
            case "ADMIN_USER_LOCK":
            case "ADMIN_USER_PASSWORD":
            case "ADMIN_LOGINS":
            case "ADMIN_FRIENDS":
            case "ADMIN_GROUPS":
            case "ADMIN_GROUP_GET":
            case "ADMIN_GROUP_MEMBERS":
            case "ADMIN_USER_ACTIVITY_EVENTS":
            case "ADMIN_GROUP_ACTIVITY_EVENTS":
            case "ADMIN_REGISTRATIONS":
            case "ADMIN_FRIEND_COUNTS":
            case "ADMIN_ACTIVITY":
            case "ADMIN_MONTHS":
            case "ADMIN_DASHBOARD":
                return admin == null ? unavailable(request) : admin.handle(request);
            case "REPORT_SUBMIT":
            case "REPORT_MINE":
            case "REPORT_GET":
            case "ADMIN_REPORTS":
            case "ADMIN_REPORT_GET":
            case "ADMIN_REPORT_MODERATE":
                return reports == null ? unavailable(request) : reports.handle(request);
            case "ASSIST_DRAFT":
                return assistant == null ? unavailable(request) : assistant.handle(request);
            case "ENTITY_STATE":
            case "ENTITY_SAVE":
            case "ENTITY_MEMBER_SET":
            case "ENTITY_DUTY_SET":
            case "ENTITY_OPEN":
            case "ENTITY_MESSAGES":
            case "ENTITY_SEARCH":
            case "ENTITY_SEND":
            case "ENTITY_TRANSFER":
            case "ENTITY_RESOLVE":
            case "ENTITY_READ":
            case "ENTITY_HIDE":
            case "ENTITY_CLEAR":
                return entities == null ? unavailable(request) : entities.handle(request);
            default:
                return new ApiResponse(request.getRequestId(), false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
        }
    }

    private ApiResponse unavailable(ApiRequest request) {
        return new ApiResponse(request.getRequestId(), false, null, "SERVICE_UNAVAILABLE", "Dịch vụ chưa được cấu hình.");
    }
}
