package com.chatsystem.backend.handler;

import java.util.Map;

import com.chatsystem.backend.model.UserInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.AdminService;

public class AdminHandler {
    private final AdminService admin;

    public AdminHandler(AdminService admin) {
        this.admin = admin;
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
                case "ADMIN_USERS":
                    data = Map.of("users", admin.listUsers(token, HandlerSupport.userFilter(payload)).stream().map(UserInfo::toMap).toList());
                    break;
                case "ADMIN_USER_GET":
                    data = Map.of("user", admin.getUser(token, HandlerSupport.id(payload, "userId")).toMap());
                    break;
                case "ADMIN_USER_CREATE":
                    data = Map.of("user", admin.createUser(token, HandlerSupport.accountForm(payload),
                            HandlerSupport.text(payload, "initialPassword")).toMap());
                    break;
                case "ADMIN_USER_UPDATE":
                    data = Map.of("user", admin.updateUser(token, HandlerSupport.id(payload, "userId"),
                            HandlerSupport.accountForm(payload)).toMap());
                    break;
                case "ADMIN_USER_DELETE":
                    admin.deleteUser(token, HandlerSupport.id(payload, "userId"));
                    break;
                case "ADMIN_USER_LOCK":
                    admin.setLocked(token, HandlerSupport.id(payload, "userId"), HandlerSupport.bool(payload, "locked"),
                            HandlerSupport.optionalText(payload, "reason"));
                    break;
                case "ADMIN_USER_PASSWORD":
                    admin.setPassword(token, HandlerSupport.id(payload, "userId"), HandlerSupport.text(payload, "password"));
                    break;
                case "ADMIN_LOGINS":
                    data = Map.of("logins", admin.listLogins(token, HandlerSupport.optionalId(payload, "userId")));
                    break;
                case "ADMIN_FRIENDS":
                    data = Map.of("users", admin.listFriends(token, HandlerSupport.id(payload, "userId")).stream().map(UserInfo::toMap).toList());
                    break;
                case "ADMIN_GROUPS":
                    data = Map.of("groups", admin.listGroups(token, HandlerSupport.groupFilter(payload)).stream()
                            .map(com.chatsystem.backend.model.ConversationInfo::toMap).toList());
                    break;
                case "ADMIN_GROUP_GET":
                    data = Map.of("group", admin.getGroup(token, HandlerSupport.id(payload, "groupId")).toMap());
                    break;
                case "ADMIN_GROUP_MEMBERS":
                    data = Map.of("members", admin.listMembers(token, HandlerSupport.id(payload, "groupId")));
                    break;
                case "ADMIN_USER_ACTIVITY_EVENTS":
                    data = Map.of("events", admin.getUserActivity(token, HandlerSupport.id(payload, "userId")));
                    break;
                case "ADMIN_GROUP_ACTIVITY_EVENTS":
                    data = Map.of("events", admin.getGroupActivity(token, HandlerSupport.id(payload, "groupId")));
                    break;
                case "ADMIN_REGISTRATIONS":
                    data = Map.of("users", admin.findRegistrations(token, HandlerSupport.statsFilter(payload)).stream().map(UserInfo::toMap).toList());
                    break;
                case "ADMIN_FRIEND_COUNTS":
                    data = Map.of("rows", admin.findFriendCounts(token, HandlerSupport.statsFilter(payload)));
                    break;
                case "ADMIN_ACTIVITY":
                    data = Map.of("rows", admin.findActivity(token, HandlerSupport.statsFilter(payload)));
                    break;
                case "ADMIN_MONTHS":
                    data = Map.of("months", admin.findMonths(token, HandlerSupport.intValue(payload, "year", 0, 1, 9999)));
                    break;
                case "ADMIN_DASHBOARD":
                    data = admin.getDashboard(token, HandlerSupport.dateBoundary(payload, "from", false),
                            HandlerSupport.dateBoundary(payload, "until", true));
                    break;
                default:
                    return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
            }
            return new ApiResponse(requestId, true, data, null, null);
        } catch (Exception failure) {
            return HandlerSupport.failure(requestId, type, failure);
        }
    }
}
