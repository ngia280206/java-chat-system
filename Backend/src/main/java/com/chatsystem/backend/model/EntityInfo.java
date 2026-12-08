package com.chatsystem.backend.model;

import java.util.HashMap;
import java.util.Map;

public record EntityInfo(long id, String identifier, String displayName, String description,
                         String avatarRef, boolean enabled, boolean available) {
    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("identifier", identifier);
        map.put("displayName", displayName);
        map.put("description", description);
        map.put("avatarRef", avatarRef);
        map.put("enabled", enabled);
        map.put("available", available);
        return map;
    }
}
