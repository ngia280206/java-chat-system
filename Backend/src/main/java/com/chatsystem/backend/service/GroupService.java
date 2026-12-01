package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.ConversationRepository;

public class GroupService {
    private final ConversationRepository conversations;
    private final SessionService sessions;

    public GroupService(ConversationRepository conversations, SessionService sessions) {
        this.conversations = conversations;
        this.sessions = sessions;
    }

    public ConversationInfo createGroup(String token, String name, String description,
                                         List<Long> memberIds) throws SQLException {
        UserAccount user = requireUser(token);
        if (name == null || name.isBlank() || name.strip().length() > 150) {
            throw new IllegalArgumentException("Group name must contain 1 to 150 characters.");
        }
        if (memberIds == null) {
            throw new IllegalArgumentException("Select at least one other group member.");
        }
        Set<Long> selected = new LinkedHashSet<>();
        for (Long memberId : memberIds) {
            if (memberId == null || memberId <= 0) {
                throw new IllegalArgumentException("Invalid group member ID.");
            }
            if (memberId != user.getId()) {
                selected.add(memberId);
            }
        }
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("Select at least one other group member.");
        }
        return conversations.createGroup(user.getId(), name.strip(), description, new ArrayList<>(selected));
    }

    public List<Map<String, Object>> getMembers(String token, long groupId) throws SQLException {
        UserAccount user = requireUser(token);
        if (groupId <= 0) {
            throw new IllegalArgumentException("Invalid group ID.");
        }
        ConversationInfo group = conversations.findById(user.getId(), groupId);
        if (group == null) {
            throw new SQLException("Current membership is required.", "42501");
        }
        if (!"GROUP".equals(group.getType())) {
            throw new IllegalArgumentException("Choose a group conversation.");
        }
        return conversations.findMembers(user.getId(), groupId);
    }

    private UserAccount requireUser(String token) throws SQLException {
        UserAccount user = sessions.requireUser(token);
        if (user == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        return user;
    }
}
