package com.chatsystem.backend.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MessageRepositoryIntegrationTest extends SocialChatRepositoryFixture {
    @Test void historyPollingSearchAndPreviewRespectPerUserVisibility() throws Exception {
        long conversationId = id(conversations.createDirect(first, second).toMap());
        var one = messages.send(first, conversationId, "one");
        var two = messages.send(second, conversationId, "two");
        var three = messages.send(first, conversationId, "three");
        assertEquals(1, one.getSequence());
        assertEquals(3, three.getSequence());
        assertNotNull(three.toMap().get("sentAt"));
        assertEquals(3, messages.findHistory(second, conversationId, 2, null).get(0).getSequence());
        assertEquals(1, messages.findHistory(second, conversationId, 2, 2L).get(0).getSequence());
        assertEquals(2, messages.findAfter(second, conversationId, 1, 200).get(0).getSequence());
        messages.hide(second, id(three.toMap()));
        assertEquals("two", conversations.findById(second, conversationId).toMap().get("lastMessagePreview"));
        assertTrue(messages.search(second, conversationId, "three", 50).isEmpty());
        assertEquals(1, messages.findAfter(second, conversationId, 1, 200).size());
        assertEquals(3, messages.clear(second, conversationId));
        assertTrue(messages.findHistory(second, conversationId, 50, null).isEmpty());
        assertEquals("", conversations.findById(second, conversationId).toMap().get("lastMessagePreview"));
        messages.send(first, conversationId, "four");
        assertEquals(4, messages.findAfter(second, conversationId, 0, 200).get(0).getSequence());
        assertEquals(4, messages.findHistory(first, conversationId, 50, null).size());
        assertEquals(2, two.getSequence());
    }

    @Test void outsiderCannotSendOrHideAndBlockedPairCannotSend() throws Exception {
        long conversationId = id(conversations.createDirect(first, second).toMap());
        long messageId = id(messages.send(first, conversationId, "Hi").toMap());
        assertEquals("23514", sqlFailure(() -> messages.send(outsider, conversationId, "No")).getSQLState());
        assertTrue(messages.findHistory(outsider, conversationId, 50, null).isEmpty());
        assertTrue(messages.findAfter(outsider, conversationId, 0, 200).isEmpty());
        assertEquals("23514", sqlFailure(() -> messages.hide(outsider, messageId)).getSQLState());
        social.blockUser(second, first);
        assertEquals("23514", sqlFailure(() -> messages.send(first, conversationId, "Blocked")).getSQLState());
        assertEquals(1, messages.findHistory(second, conversationId, 50, null).size());
    }
}
