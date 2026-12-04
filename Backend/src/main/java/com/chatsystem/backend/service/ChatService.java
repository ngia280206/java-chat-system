package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.EncryptedPayload;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.ConversationRepository;
import com.chatsystem.backend.repository.MessageRepository;
import com.chatsystem.backend.repository.GroupKeyRepository;

public class ChatService {
    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final SessionService sessions;
    private final GroupKeyRepository keys;

    public ChatService(ConversationRepository conversations, MessageRepository messages, SessionService sessions) {
        this(conversations, messages, sessions, null);
    }

    public ChatService(ConversationRepository conversations, MessageRepository messages, SessionService sessions,
                       GroupKeyRepository keys) {
        this.conversations = conversations;
        this.messages = messages;
        this.sessions = sessions;
        this.keys = keys;
    }

    public List<ConversationInfo> getConversations(String token) throws SQLException {
        UserAccount user = requireUser(token);
        return conversations.findByUser(user.getId());
    }

    public ConversationInfo startConversation(String token, long targetId) throws SQLException {
        UserAccount user = requireUser(token);
        if (targetId <= 0 || targetId == user.getId()) {
            throw new IllegalArgumentException("Choose another valid account.");
        }
        // The SQL function locks the pair and checks active accounts and blocking.
        return conversations.createDirect(user.getId(), targetId);
    }

    public MessageInfo sendMessage(String token, long conversationId, String content) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), conversationId);
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Message content cannot be empty.");
        }
        return messages.send(user.getId(), conversationId, content);
    }

    public MessageInfo sendEncryptedMessage(String token, long groupId, EncryptedPayload payload) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), groupId);
        ConversationInfo group = conversations.findById(user.getId(), groupId);
        if (group == null) {
            throw new SQLException("Current membership is required.", "42501");
        }
        if (!"GROUP".equals(group.getType()) || !"E2EE".equals(group.getEncryptionMode())) {
            throw new IllegalArgumentException("Choose an encrypted group conversation.");
        }
        if (payload == null || payload.getCiphertext() == null || payload.getCiphertext().length < 16
                || payload.getNonce() == null || payload.getNonce().length != 12 || payload.getKeyVersion() <= 0) {
            throw new IllegalArgumentException("Ciphertext with an authentication tag, a 12-byte nonce and a positive key version are required.");
        }
        long deviceId = sessions.requireVerifiedDevice(token);
        if (keys == null) {
            throw new IllegalStateException("Group key repository is not configured.");
        }
        if (keys.findCurrentVersion(groupId) != payload.getKeyVersion()) {
            throw new SQLException("Group key version has changed. Reload the group.", "23505");
        }
        keys.findForDevice(user.getId(), deviceId, groupId, payload.getKeyVersion());
        // The repository rechecks membership and the current key inside the send transaction.
        return messages.sendEncrypted(user.getId(), groupId, payload);
    }

    public List<MessageInfo> getHistory(String token, long conversationId, int limit,
                                        Long beforeSequence) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), conversationId);
        validateLimit(limit);
        if (beforeSequence != null && beforeSequence <= 0) {
            throw new IllegalArgumentException("History sequence must be positive.");
        }
        return ascending(messages.findHistory(user.getId(), conversationId, limit, beforeSequence));
    }

    public List<MessageInfo> getNewMessages(String token, long conversationId, long afterSequence,
                                            int limit) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), conversationId);
        validateLimit(limit);
        if (afterSequence < 0) {
            throw new IllegalArgumentException("Message sequence cannot be negative.");
        }
        return messages.findAfter(user.getId(), conversationId, afterSequence, limit);
    }

    public Map<String, Object> getMessages(String token, long conversationId, int limit,
                                           Long beforeSequence, Long afterSequence) throws SQLException {
        if (beforeSequence != null && afterSequence != null) {
            throw new IllegalArgumentException("Use only one message cursor.");
        }
        List<MessageInfo> page;
        boolean more = false;
        if (afterSequence != null) {
            page = getNewMessages(token, conversationId, afterSequence, limit);
            if (page.size() == limit) {
                long lastSequence = page.get(page.size() - 1).getSequence();
                more = !getNewMessages(token, conversationId, lastSequence, 1).isEmpty();
            }
        } else {
            page = getHistory(token, conversationId, limit, beforeSequence);
            if (page.size() == limit) {
                long firstSequence = page.get(0).getSequence();
                more = !getHistory(token, conversationId, 1, firstSequence).isEmpty();
            }
        }
        List<Map<String, Object>> data = new ArrayList<>();
        for (MessageInfo message : page) {
            data.add(message.toMap());
        }
        return Map.of("messages", data, "more", more);
    }

    public List<MessageInfo> searchMessages(String token, long conversationId, String query,
                                             int limit) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), conversationId);
        validateLimit(limit);
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search text cannot be empty.");
        }
        return ascending(messages.search(user.getId(), conversationId, query, limit));
    }

    public void hideMessage(String token, long messageId) throws SQLException {
        UserAccount user = requireUser(token);
        if (messageId <= 0) {
            throw new IllegalArgumentException("Invalid message ID.");
        }
        // The database verifies membership and visibility before hiding the message.
        messages.hide(user.getId(), messageId);
    }

    public void hideMessages(String token, long conversationId, List<Long> ids) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), conversationId);
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("Select at least one message to hide.");
        }
        var selected = new java.util.LinkedHashSet<Long>();
        for (Long id : ids) {
            if (id == null || id <= 0) {
                throw new IllegalArgumentException("Invalid message ID.");
            }
            selected.add(id);
        }
        messages.hideMany(user.getId(), conversationId, new ArrayList<>(selected));
    }

    public void clearHistory(String token, long conversationId) throws SQLException {
        clearHistoryThroughSequence(token, conversationId);
    }

    public long clearHistoryThroughSequence(String token, long conversationId) throws SQLException {
        UserAccount user = requireUser(token);
        requireMember(user.getId(), conversationId);
        return messages.clear(user.getId(), conversationId);
    }

    private UserAccount requireUser(String token) throws SQLException {
        UserAccount user = sessions.requireUser(token);
        if (user == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        return user;
    }

    private void requireMember(long actorId, long conversationId) throws SQLException {
        if (conversationId <= 0) {
            throw new IllegalArgumentException("Invalid conversation ID.");
        }
        if (!conversations.isMember(actorId, conversationId)) {
            throw new SQLException("Current membership is required.", "42501");
        }
    }

    private void validateLimit(int limit) {
        if (limit < 1 || limit > 200) {
            throw new IllegalArgumentException("Page size must be between 1 and 200.");
        }
    }

    private List<MessageInfo> ascending(List<MessageInfo> source) {
        List<MessageInfo> result = new ArrayList<>(source);
        result.sort(Comparator.comparingLong(MessageInfo::getSequence));
        return result;
    }
}
