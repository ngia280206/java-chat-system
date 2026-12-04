package com.chatsystem.backend.model;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class DeviceInfo {
    private final long deviceId;
    private final long userId;
    private final byte[] publicKey;

    public DeviceInfo(long deviceId, long userId, byte[] publicKey) {
        this.deviceId = deviceId;
        this.userId = userId;
        this.publicKey = publicKey;
    }

    public long getDeviceId() {
        return deviceId;
    }

    public long getUserId() {
        return userId;
    }

    public byte[] getPublicKey() {
        return publicKey;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("deviceId", deviceId);
        map.put("userId", userId);
        map.put("publicKey", publicKey == null ? null : Base64.getEncoder().encodeToString(publicKey));
        return map;
    }
}
