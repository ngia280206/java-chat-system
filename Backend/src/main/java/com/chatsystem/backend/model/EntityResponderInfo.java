package com.chatsystem.backend.model;

import java.util.HashMap;
import java.util.Map;

public record EntityResponderInfo(long entityId, long userId, String displayName,
                                  boolean onDuty, boolean online) {
    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("entityId", entityId);
        map.put("userId", userId);
        map.put("displayName", displayName);
        map.put("onDuty", onDuty);
        map.put("online", online);
        return map;
    }
}
