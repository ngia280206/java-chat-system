package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.repository.ConversationRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroupServiceTest extends AccountServiceFixture {
    private final SessionService sessions = new SessionService(users);
    private final String token = sessions.createSessionToken(1);
    private List<Long> selected;
    private long actor;
    private ConversationInfo visible = new ConversationInfo(10, "GROUP", 1, Instant.EPOCH,
            "Group", "Description", null, "", null);
    private final GroupService groups = new GroupService(new ConversationRepository(null) {
        @Override public ConversationInfo createGroup(long id, String name, String description, List<Long> members) {
            actor = id;
            selected = members;
            return new ConversationInfo(10, "GROUP", id, Instant.EPOCH, name, description, null, "", null);
        }
        @Override public ConversationInfo findById(long id, long groupId) { return visible; }
        @Override public List<Map<String, Object>> findMembers(long id, long groupId) { return List.of(); }
    }, sessions);

    @Test void preservesDescriptionAndDeduplicatesSelectedMembers() throws Exception {
        var result = groups.createGroup(token, "  Study group  ", "Mô tả", List.of(1L, 2L, 2L, 3L));
        assertEquals("Study group", result.toMap().get("name"));
        assertEquals("Mô tả", result.toMap().get("description"));
        assertEquals(List.of(2L, 3L), selected);
        assertEquals(1, actor);
    }

    @Test void requiresAnotherValidMemberAndValidName() {
        assertThrows(IllegalArgumentException.class, () -> groups.createGroup(token, "Group", null, List.of(1L)));
        assertThrows(IllegalArgumentException.class, () -> groups.createGroup(token, "Group", null, List.of(-1L)));
        assertThrows(IllegalArgumentException.class, () -> groups.createGroup(token, "Group", null, null));
        assertThrows(IllegalArgumentException.class, () -> groups.createGroup(token, " ", null, List.of(2L)));
        assertThrows(IllegalArgumentException.class, () -> groups.createGroup(token, "x".repeat(151), null, List.of(2L)));
        assertThrows(SecurityException.class, () -> groups.createGroup(null, "Group", null, List.of(2L)));
    }

    @Test void memberListingRejectsNonMembersAndDirectConversations() {
        visible = null;
        assertEquals("42501", assertThrows(SQLException.class, () -> groups.getMembers(token, 10)).getSQLState());
        visible = new ConversationInfo(10, "DIRECT", 1, Instant.EPOCH, "", null, null, "", null);
        assertThrows(IllegalArgumentException.class, () -> groups.getMembers(token, 10));
        assertThrows(SecurityException.class, () -> groups.getMembers("invalid", 10));
    }
}
