package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.repository.ConversationRepository;
import com.chatsystem.backend.repository.MessageRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChatServiceTest extends AccountServiceFixture {
    private final SessionService sessions = new SessionService(users);
    private final String token = sessions.createSessionToken(1);
    private final List<MessageInfo> stored = new ArrayList<>();
    private boolean member = true;
    private long actor;
    private final ConversationRepository conversations = new ConversationRepository(null) {
        @Override public boolean isMember(long actorId, long conversationId) {
            actor = actorId;
            return member && conversationId == 10;
        }
    };
    private final MessageRepository messages = new MessageRepository(null) {
        @Override public List<MessageInfo> findHistory(long actorId, long id, int limit, Long before) {
            return stored.stream().filter(m -> before == null || m.getSequence() < before)
                    .sorted(Comparator.comparingLong(MessageInfo::getSequence).reversed()).limit(limit).toList();
        }
        @Override public List<MessageInfo> findAfter(long actorId, long id, long after, int limit) {
            return stored.stream().filter(m -> m.getSequence() > after).limit(limit).toList();
        }
        @Override public MessageInfo send(long actorId, long id, String content) {
            actor = actorId;
            return new MessageInfo(90, id, actorId, 1, content, Instant.EPOCH);
        }
        @Override public long clear(long actorId, long id) { return 42; }
    };
    private final ChatService chat = new ChatService(conversations, messages, sessions);

    @Test void membershipAndTokenAreCheckedForEveryConversationOperation() throws Exception {
        member = false;
        assertEquals("42501", assertThrows(SQLException.class,
                () -> chat.sendMessage(token, 10, "Hi")).getSQLState());
        assertThrows(SQLException.class, () -> chat.getHistory(token, 10, 50, null));
        assertThrows(SQLException.class, () -> chat.getNewMessages(token, 10, 0, 50));
        assertThrows(SQLException.class, () -> chat.searchMessages(token, 10, "Hi", 50));
        assertThrows(SQLException.class, () -> chat.clearHistory(token, 10));
        assertThrows(SecurityException.class, () -> chat.sendMessage("invalid", 10, "Hi"));
        assertThrows(SecurityException.class, () -> chat.hideMessage(null, 1));
        sessions.invalidateSession(token);
        assertThrows(SecurityException.class, () -> chat.getConversations(token));
    }

    @Test void historyAndPollingReportMoreEvenAtMaximumPageSize() throws Exception {
        for (int sequence = 1; sequence <= 401; sequence++) {
            stored.add(new MessageInfo(sequence, 10, 2, sequence, "Hi", Instant.EPOCH));
        }
        assertPage(chat.getMessages(token, 10, 200, null, 0L), 1, 200, true);
        assertPage(chat.getMessages(token, 10, 200, null, 200L), 201, 400, true);
        assertPage(chat.getMessages(token, 10, 200, null, 400L), 401, 401, false);
        assertPage(chat.getMessages(token, 10, 200, null, null), 202, 401, true);
        assertPage(chat.getMessages(token, 10, 200, 202L, null), 2, 201, true);
        assertPage(chat.getMessages(token, 10, 200, 2L, null), 1, 1, false);
        stored.remove(400);
        assertPage(chat.getMessages(token, 10, 200, null, 200L), 201, 400, false);
    }

    @Test void validatesCursorsAndUsesActorFromSession() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> chat.getMessages(token, 10, 1, 2L, 0L));
        assertThrows(IllegalArgumentException.class, () -> chat.getHistory(token, 10, 201, null));
        assertThrows(IllegalArgumentException.class, () -> chat.getHistory(token, 10, 1, 0L));
        assertThrows(IllegalArgumentException.class, () -> chat.getNewMessages(token, 10, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> chat.sendMessage(token, 10, " \t"));
        assertThrows(IllegalArgumentException.class, () -> chat.startConversation(token, 1));
        assertEquals(1L, chat.sendMessage(token, 10, "Hi").toMap().get("senderId"));
        assertEquals(1, actor);
        assertEquals(42, chat.clearHistoryThroughSequence(token, 10));
    }

    @Test void nullableEncryptedContentCanBeSerialized() {
        assertNull(new MessageInfo(1, 10, 2, 1, null, Instant.EPOCH).toMap().get("content"));
    }

    private void assertPage(Map<String, Object> page, long first, long last, boolean more) {
        List<?> values = (List<?>) page.get("messages");
        assertEquals(first, ((Map<?, ?>) values.get(0)).get("sequence"));
        assertEquals(last, ((Map<?, ?>) values.get(values.size() - 1)).get("sequence"));
        assertEquals(more, page.get("more"));
    }
}
