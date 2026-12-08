package com.chatsystem.backend.handler;

import java.util.Map;

import com.chatsystem.backend.protocol.ApiRequest;
import com.chatsystem.backend.protocol.ApiResponse;
import com.chatsystem.backend.service.PresenceService;
import com.chatsystem.backend.service.SessionService;
import com.chatsystem.backend.service.EntityService;

public class PresenceHandler {
    private final PresenceService presence;
    private final SessionService sessions;
    private final EntityService entities;

    public PresenceHandler(PresenceService presence, SessionService sessions) {
        this(presence, sessions, null);
    }

    public PresenceHandler(PresenceService presence, SessionService sessions, EntityService entities) {
        this.presence = presence;
        this.sessions = sessions;
        this.entities = entities;
    }

    public ApiResponse handle(ApiRequest request) {
        String requestId = request.getRequestId();
        String type = request.getType();
        if (!"PRESENCE_HEARTBEAT".equals(type) && !"PRESENCE_OFFLINE".equals(type)) {
            return new ApiResponse(requestId, false, null, "INVALID_REQUEST_TYPE", "Invalid request type: " + type);
        }
        try {
            String token = request.getToken();
            if ("PRESENCE_HEARTBEAT".equals(type)) {
                presence.heartbeat(token);
                if (entities != null) entities.onHeartbeat(token);
            } else {
                if (sessions.requireUser(token) == null) {
                    throw new SecurityException("Invalid or expired session token.");
                }
                presence.markOffline(token);
            }
            return new ApiResponse(requestId, true, Map.of(), null, null);
        } catch (Exception e) {
            return HandlerSupport.failure(requestId, e);
        }
    }
}
