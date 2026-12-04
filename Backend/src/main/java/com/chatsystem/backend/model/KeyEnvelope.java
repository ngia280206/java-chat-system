package com.chatsystem.backend.model;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class KeyEnvelope {
    private final long deviceId;
    private final byte[] wrappedKey;

    public KeyEnvelope(long deviceId, byte[] wrappedKey) {
        this.deviceId = deviceId;
        this.wrappedKey = wrappedKey;
    }

    public long getDeviceId() {
        return deviceId;
    }

    public byte[] getWrappedKey() {
        return wrappedKey;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("deviceId", deviceId);
        map.put("wrappedKey", wrappedKey == null ? null : Base64.getEncoder().encodeToString(wrappedKey));
        return map;
    }
}
