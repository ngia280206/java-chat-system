package com.chatsystem.backend.handler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.DeviceInfo;
import com.chatsystem.backend.model.EncryptedPayload;
import com.chatsystem.backend.model.GroupRole;
import com.chatsystem.backend.model.KeyEnvelope;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.ChatService;
import com.chatsystem.backend.service.GroupService;
import com.chatsystem.backend.service.SessionService;

public class ChatHandler {
    private final ChatService chat;
    private final GroupService groups;
    private final SessionService sessions;

    public ChatHandler(ChatService chat, GroupService groups) {
        this(chat, groups, null);
    }

    public ChatHandler(ChatService chat, GroupService groups, SessionService sessions) {
        this.chat = chat;
        this.groups = groups;
        this.sessions = sessions;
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
                case "DEVICE_REGISTER":
                    requireSessions();
                    data = sessions.startDeviceVerification(token, HandlerSupport.bytes(payload, "publicKey"));
                    break;
                case "DEVICE_VERIFY":
                    requireSessions();
                    long deviceId = sessions.verifyDevice(token, HandlerSupport.text(payload, "challengeId"),
                            HandlerSupport.bytes(payload, "response"));
                    data = Map.of("deviceId", deviceId);
                    break;
                case "DEVICE_LIST":
                    Long deviceGroupId = payload.get("groupId") == null ? null : HandlerSupport.id(payload, "groupId");
                    List<Map<String, Object>> devices = new ArrayList<>();
                    for (DeviceInfo device : groups.getDevices(token, HandlerSupport.ids(payload, "userIds"), deviceGroupId)) {
                        devices.add(device.toMap());
                    }
                    data = Map.of("devices", devices);
                    break;
                case "CONVERSATIONS":
                    List<Map<String, Object>> conversations = new ArrayList<>();
                    for (ConversationInfo conversation : chat.getConversations(token)) {
                        conversations.add(conversation.toMap());
                    }
                    data = Map.of("conversations", conversations);
                    break;
                case "DIRECT_OPEN":
                    data = chat.startConversation(token, HandlerSupport.id(payload, "targetId")).toMap();
                    break;
                case "MESSAGES":
                    data = chat.getMessages(token, HandlerSupport.id(payload, "conversationId"),
                            HandlerSupport.limit(payload), HandlerSupport.cursor(payload, "beforeSequence"),
                            HandlerSupport.cursor(payload, "afterSequence"));
                    break;
                case "MESSAGE_SEND":
                    data = chat.sendMessage(token, HandlerSupport.id(payload, "conversationId"),
                            HandlerSupport.text(payload, "content")).toMap();
                    break;
                case "MESSAGE_SEND_ENCRYPTED":
                    EncryptedPayload encrypted = new EncryptedPayload(HandlerSupport.bytes(payload, "ciphertext"),
                            HandlerSupport.bytes(payload, "nonce"), HandlerSupport.version(payload, "keyVersion", false));
                    data = chat.sendEncryptedMessage(token, HandlerSupport.id(payload, "conversationId"), encrypted).toMap();
                    break;
                case "MESSAGE_SEARCH":
                    List<Map<String, Object>> messages = new ArrayList<>();
                    for (MessageInfo message : chat.searchMessages(token, HandlerSupport.id(payload, "conversationId"),
                            HandlerSupport.text(payload, "query"), HandlerSupport.limit(payload))) {
                        messages.add(message.toMap());
                    }
                    data = Map.of("messages", messages);
                    break;
                case "MESSAGE_HIDE":
                    chat.hideMessage(token, HandlerSupport.id(payload, "messageId"));
                    break;
                case "MESSAGE_HIDE_MANY":
                    chat.hideMessages(token, HandlerSupport.id(payload, "conversationId"), HandlerSupport.ids(payload, "messageIds"));
                    break;
                case "MESSAGE_CLEAR":
                    long sequence = chat.clearHistoryThroughSequence(token, HandlerSupport.id(payload, "conversationId"));
                    data = Map.of("clearedThroughSequence", sequence);
                    break;
                case "GROUP_CREATE":
                    String name = HandlerSupport.text(payload, "name");
                    String description = HandlerSupport.optionalText(payload, "description");
                    List<Long> memberIds = HandlerSupport.ids(payload, "memberIds");
                    String mode = HandlerSupport.optionalText(payload, "encryptionMode");
                    if (mode == null || "E2EE".equals(mode)) {
                        data = groups.createEncryptedGroup(token, name, description, memberIds, envelopes(payload)).toMap();
                    } else if ("NONE".equals(mode)) {
                        if (payload.containsKey("envelopes") && !envelopes(payload).isEmpty()) {
                            throw new IllegalArgumentException("An unencrypted group does not use key envelopes.");
                        }
                        data = groups.createGroup(token, name, description, memberIds).toMap();
                    } else {
                        throw new IllegalArgumentException("Encryption mode must be E2EE or NONE.");
                    }
                    break;
                case "GROUP_MEMBERS":
                    data = Map.of("members", groups.getMembers(token, HandlerSupport.id(payload, "groupId")));
                    break;
                case "GROUP_UPDATE":
                    groups.updateGroup(token, HandlerSupport.id(payload, "groupId"), HandlerSupport.text(payload, "name"),
                            HandlerSupport.optionalText(payload, "description"));
                    break;
                case "GROUP_ROLE":
                    GroupRole role;
                    try {
                        role = GroupRole.valueOf(HandlerSupport.text(payload, "role"));
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("Group role must be ADMIN or MEMBER.");
                    }
                    groups.changeRole(token, HandlerSupport.id(payload, "groupId"), HandlerSupport.id(payload, "userId"), role);
                    break;
                case "GROUP_ADD_MEMBER":
                case "GROUP_REMOVE_MEMBER":
                    long memberGroupId = HandlerSupport.id(payload, "groupId");
                    long userId = HandlerSupport.id(payload, "userId");
                    int expectedVersion = HandlerSupport.version(payload, "expectedVersion", true);
                    List<KeyEnvelope> next = payload.containsKey("envelopes") ? envelopes(payload) : List.of();
                    if ("GROUP_ADD_MEMBER".equals(type)) {
                        groups.addMember(token, memberGroupId, userId, expectedVersion, next);
                    } else {
                        groups.removeMember(token, memberGroupId, userId, expectedVersion, next);
                    }
                    data = Map.of("keyVersion", expectedVersion == 0 ? 0 : expectedVersion + 1);
                    break;
                case "GROUP_ROTATE_KEY":
                    int previousVersion = HandlerSupport.version(payload, "expectedVersion", false);
                    groups.rotateKey(token, HandlerSupport.id(payload, "groupId"), previousVersion, envelopes(payload));
                    data = Map.of("keyVersion", previousVersion + 1);
                    break;
                case "GROUP_KEY_GET":
                    data = groups.getKeyEnvelope(token, HandlerSupport.id(payload, "groupId"),
                            HandlerSupport.version(payload, "keyVersion", false)).toMap();
                    break;
                case "GROUP_KEY_VERSION":
                    data = Map.of("keyVersion", groups.getCurrentKeyVersion(token, HandlerSupport.id(payload, "groupId")));
                    break;
                default:
                    return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
            }
            return new ApiResponse(requestId, true, data, null, null);
        } catch (Exception e) {
            return HandlerSupport.failure(requestId, type, e);
        }
    }

    private List<KeyEnvelope> envelopes(Map<String, Object> payload) {
        if (!(payload.get("envelopes") instanceof List<?> values)) {
            throw new IllegalArgumentException("Key envelopes must be a list.");
        }
        List<KeyEnvelope> result = new ArrayList<>();
        for (Object value : values) {
            if (!(value instanceof Map<?, ?> entry)) {
                throw new IllegalArgumentException("Each key envelope must be an object.");
            }
            long deviceId = HandlerSupport.integer(entry.get("deviceId"), "deviceId");
            if (deviceId <= 0) throw new IllegalArgumentException("Device ID must be positive.");
            result.add(new KeyEnvelope(deviceId, HandlerSupport.bytes(entry, "wrappedKey")));
        }
        return result;
    }

    private void requireSessions() {
        if (sessions == null) throw new IllegalStateException("Session service is not configured.");
    }
}
