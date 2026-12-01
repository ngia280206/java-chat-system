package com.chatsystem.backend.repository;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConversationRepositoryIntegrationTest extends SocialChatRepositoryFixture {
    @Test void directConversationIsReusedAndRestrictedToMembers() throws Exception {
        long conversationId = id(conversations.createDirect(first, second).toMap());
        assertEquals(conversationId, id(conversations.createDirect(second, first).toMap()));
        assertTrue(conversations.isMember(first, conversationId));
        assertTrue(conversations.isMember(second, conversationId));
        assertFalse(conversations.isMember(outsider, conversationId));
        assertNull(conversations.findById(outsider, conversationId));
        assertEquals(second, ((java.util.Map<?, ?>) conversations.findById(first, conversationId).toMap().get("peer")).get("id"));
        social.blockUser(second, first);
        assertEquals("23514", sqlFailure(() -> conversations.createDirect(first, second)).getSQLState());
    }

    @Test void groupDescriptionAndSelectedMembersPersistTogether() throws Exception {
        var group = conversations.createGroup(first, "Nhóm học", "Mô tả nhóm", List.of(second)).toMap();
        long groupId = id(group);
        assertEquals("Mô tả nhóm", conversations.findById(second, groupId).toMap().get("description"));
        var members = conversations.findMembers(first, groupId);
        assertEquals(2, members.size());
        assertEquals("ADMIN", members.stream().filter(member -> Long.valueOf(first).equals(member.get("userId")))
                .findFirst().orElseThrow().get("role"));
        assertTrue(conversations.findMembers(outsider, groupId).isEmpty());
        social.blockUser(first, outsider);
        assertEquals("23514", sqlFailure(() -> conversations.createGroup(first, "Blocked", null, List.of(outsider))).getSQLState());
    }

    @Test void groupFailureRollsBackConversationAndMembers() throws Exception {
        int before = conversations.findByUser(first).size();
        sqlFailure(() -> conversations.createGroup(first, "Invalid", "Description", List.of(second, Long.MAX_VALUE)));
        assertEquals(before, conversations.findByUser(first).size());
    }
}
