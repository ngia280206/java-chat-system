package com.chatsystem.backend.model;

import java.util.HashMap;
import java.util.Map;

public class LoginResult {
    private final UserInfo user;
    private final String sessionToken;

    public LoginResult(UserInfo user, String sessionToken) {
        this.user = user;
        this.sessionToken = sessionToken;
    }
    public String getToken() {
        return sessionToken;
    }
    public UserInfo getUser() {
        return user;
    }
    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("user", user.toMap());
        map.put("token", sessionToken);
        return map;
    }

}
