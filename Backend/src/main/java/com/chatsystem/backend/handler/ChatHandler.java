package com.chatsystem.backend.handler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.ChatService;
import com.chatsystem.backend.service.GroupService;

public class ChatHandler {
    private final ChatService chat;
    private final GroupService groups;

    public ChatHandler(ChatService chat, GroupService groups) {
        this.chat = chat;
        this.groups = groups;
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
                case "MESSAGE_CLEAR":
                    long sequence = chat.clearHistoryThroughSequence(token, HandlerSupport.id(payload, "conversationId"));
                    data = Map.of("clearedThroughSequence", sequence);
                    break;
                case "GROUP_CREATE":
                    String description = null;
                    if (payload.get("description") != null) {
                        if (!(payload.get("description") instanceof String)) {
                            throw new IllegalArgumentException("Group description must be text.");
                        }
                        description = (String) payload.get("description");
                    }
                    if (!(payload.get("memberIds") instanceof List<?> values)) {
                        throw new IllegalArgumentException("Group member IDs must be a list.");
                    }
                    List<Long> memberIds = new ArrayList<>();
                    for (Object value : values) {
                        memberIds.add(HandlerSupport.integer(value, "memberIds"));
                    }
                    data = groups.createGroup(token, HandlerSupport.text(payload, "name"), description, memberIds).toMap();
                    break;
                case "GROUP_MEMBERS":
                    data = Map.of("members", groups.getMembers(token, HandlerSupport.id(payload, "groupId")));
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
