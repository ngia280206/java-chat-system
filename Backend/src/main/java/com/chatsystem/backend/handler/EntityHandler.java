package com.chatsystem.backend.handler;

import com.chatsystem.backend.model.EntityInfo;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.EntityService;

import java.util.Map;

public class EntityHandler {
    private final EntityService entities;

    public EntityHandler(EntityService entities) {
        this.entities = entities;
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
            Long actingEntityId = HandlerSupport.optionalId(payload, "actingEntityId");
            Map<String, Object> data;
            switch (type) {
                case "ENTITY_STATE" -> data = entities.state(token, actingEntityId);
                case "ENTITY_SAVE" -> {
                    Long id = HandlerSupport.optionalId(payload, "id");
                    var entity = new EntityInfo(id == null ? 0 : id, HandlerSupport.text(payload, "identifier"),
                            HandlerSupport.text(payload, "displayName"), HandlerSupport.optionalText(payload, "description"),
                            HandlerSupport.optionalText(payload, "avatarRef"), HandlerSupport.bool(payload, "enabled"), false);
                    data = entities.save(token, entity).toMap();
                }
                case "ENTITY_MEMBER_SET" -> {
                    entities.setMember(token, HandlerSupport.id(payload, "entityId"), HandlerSupport.id(payload, "userId"),
                            HandlerSupport.bool(payload, "present"));
                    data = Map.of();
                }
                case "ENTITY_DUTY_SET" -> {
                    entities.setDuty(token, HandlerSupport.id(payload, "entityId"), HandlerSupport.bool(payload, "onDuty"));
                    data = Map.of();
                }
                case "ENTITY_OPEN" -> {
                    if (actingEntityId != null) {
                        throw new IllegalArgumentException("Switch to your personal identity before contacting an entity.");
                    }
                    data = entities.open(token, HandlerSupport.id(payload, "entityId")).toMap();
                }
                case "ENTITY_MESSAGES" -> data = entities.history(token, HandlerSupport.id(payload, "threadId"),
                        actingEntityId, HandlerSupport.cursor(payload, "beforeSequence"),
                        HandlerSupport.cursor(payload, "afterSequence"), HandlerSupport.limit(payload));
                case "ENTITY_SEARCH" -> data = Map.of("messages", entities.search(token,
                        HandlerSupport.id(payload, "threadId"), actingEntityId, HandlerSupport.text(payload, "query"),
                        HandlerSupport.limit(payload)).stream().map(MessageInfo::toMap).toList());
                case "ENTITY_SEND" -> data = entities.send(token, HandlerSupport.id(payload, "threadId"),
                        actingEntityId, HandlerSupport.text(payload, "content")).toMap();
                case "ENTITY_TRANSFER" -> data = entities.transfer(token, HandlerSupport.id(payload, "threadId"),
                        requireEntityScope(actingEntityId), HandlerSupport.id(payload, "targetUserId")).toMap();
                case "ENTITY_RESOLVE" -> data = entities.resolve(token, HandlerSupport.id(payload, "threadId"),
                        requireEntityScope(actingEntityId)).toMap();
                case "ENTITY_READ" -> {
                    entities.markRead(token, HandlerSupport.id(payload, "threadId"), actingEntityId,
                            HandlerSupport.integer(payload.get("throughSequence"), "throughSequence"));
                    data = Map.of();
                }
                case "ENTITY_HIDE" -> {
                    entities.hide(token, HandlerSupport.id(payload, "threadId"), actingEntityId,
                            HandlerSupport.ids(payload, "messageIds"));
                    data = Map.of();
                }
                case "ENTITY_CLEAR" -> data = Map.of("clearedThroughSequence",
                        entities.clear(token, HandlerSupport.id(payload, "threadId"), actingEntityId));
                default -> {
                    return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
                }
            }
            return new ApiResponse(requestId, true, data, null, null);
        } catch (Exception failure) {
            return HandlerSupport.failure(requestId, type, failure);
        }
    }

    private long requireEntityScope(Long actingEntityId) {
        if (actingEntityId == null) throw new IllegalArgumentException("actingEntityId is required.");
        return actingEntityId;
    }
}
