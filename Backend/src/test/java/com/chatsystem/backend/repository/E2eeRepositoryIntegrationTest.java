package com.chatsystem.backend.repository;

import java.util.List;
import java.util.Base64;

import com.chatsystem.backend.model.EncryptedPayload;
import com.chatsystem.backend.model.KeyEnvelope;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class E2eeRepositoryIntegrationTest extends SocialChatRepositoryFixture {
    private long device(long userId, int key) throws Exception {
        return new DeviceRepository(repositoryFactory).registerOrFind(userId, new byte[]{(byte) key});
    }

    private KeyEnvelope envelope(long deviceId) {
        return new KeyEnvelope(deviceId, new byte[]{1, 2, 3});
    }

    private EncryptedPayload payload(int version) {
        return new EncryptedPayload(new byte[32], new byte[12], version);
    }

    @Test void devicesAreReusedFilteredAndCannotBeReregisteredAfterRevocation() throws Exception {
        DeviceRepository devices = new DeviceRepository(repositoryFactory);
        long firstDevice = device(first, 1);
        assertEquals(firstDevice, device(first, 1));
        device(first, 2);
        device(second, 3);
        assertEquals(2, devices.findActiveDevices(List.of(first, first)).size());
        assertTrue(devices.findActiveDevices(List.of()).isEmpty());
        try (var statement = tx.prepareStatement("UPDATE chat.user_devices SET revoked_at = clock_timestamp() WHERE device_id = ?")) {
            statement.setLong(1, firstDevice);
            statement.executeUpdate();
        }
        assertEquals(1, devices.findActiveDevices(List.of(first)).size());
        assertEquals("42501", sqlFailure(() -> device(first, 1)).getSQLState());
    }

    @Test void encryptedCreationRequiresEveryDeviceAndRollsBackOnFailure() throws Exception {
        long a = device(first, 1);
        long a2 = device(first, 2);
        long b = device(second, 3);
        int before = conversations.findByUser(first).size();
        sqlFailure(() -> conversations.createGroup(first, "Missing device", null, List.of(second), List.of(envelope(a), envelope(b))));
        assertEquals(before, conversations.findByUser(first).size());
        var group = conversations.createGroup(first, "Encrypted", "Description", List.of(second),
                List.of(envelope(a), envelope(a2), envelope(b))).toMap();
        long groupId = id(group);
        assertEquals("E2EE", group.get("encryptionMode"));
        assertEquals("Description", group.get("description"));
        assertEquals(1, new GroupKeyRepository(repositoryFactory).findCurrentVersion(groupId));
    }

    @Test void rotationRemovesEveryDeviceOfRemovedMemberAndRejectsOldVersions() throws Exception {
        long a = device(first, 1);
        long b = device(second, 2);
        long b2 = device(second, 3);
        long groupId = id(conversations.createGroup(first, "Group", null, List.of(second),
                List.of(envelope(a), envelope(b), envelope(b2))).toMap());
        GroupKeyRepository keys = new GroupKeyRepository(repositoryFactory);
        var sent = messages.sendEncrypted(first, groupId, payload(1)).toMap();
        assertNull(sent.get("content"));
        assertEquals(Base64.getEncoder().encodeToString(new byte[32]), sent.get("ciphertext"));
        assertEquals(1, messages.findHistory(second, groupId, 50, null).get(0).toMap().get("keyVersion"));
        assertEquals(1, messages.findAfter(second, groupId, 0, 50).size());
        assertEquals("42501", sqlFailure(() -> keys.findForDevice(first, b, groupId, 1)).getSQLState());
        assertEquals("42501", sqlFailure(() -> conversations.removeMember(second, groupId, first, 1, List.of(envelope(b), envelope(b2)))).getSQLState());

        sqlFailure(() -> conversations.removeMember(first, groupId, second, 1, List.of(envelope(a), envelope(b))));
        assertTrue(conversations.isMember(second, groupId));
        assertEquals(1, keys.findCurrentVersion(groupId));
        conversations.removeMember(first, groupId, second, 1, List.of(envelope(a)));
        assertEquals(2, keys.findCurrentVersion(groupId));
        assertFalse(conversations.isMember(second, groupId));
        assertArrayEquals(new byte[]{1, 2, 3}, keys.findForDevice(first, a, groupId, 1).getWrappedKey());
        assertEquals("42501", sqlFailure(() -> keys.findForDevice(second, b2, groupId, 1)).getSQLState());
        sqlFailure(() -> messages.sendEncrypted(first, groupId, payload(1)));
        sqlFailure(() -> messages.sendEncrypted(second, groupId, payload(2)));
        messages.sendEncrypted(first, groupId, payload(2));
        assertEquals("23505", sqlFailure(() -> conversations.rotateKey(first, groupId, 1, List.of(envelope(a)))).getSQLState());
    }

    @Test void groupManagementPreservesAdminAndNewMemberHistoryBoundary() throws Exception {
        long a = device(first, 1);
        long b = device(second, 2);
        long c = device(outsider, 3);
        long groupId = id(conversations.createGroup(first, "Group", null, List.of(second),
                List.of(envelope(a), envelope(b))).toMap());
        messages.sendEncrypted(first, groupId, payload(1));
        sqlFailure(() -> conversations.updateGroup(second, groupId, "No permission", null));
        conversations.updateGroup(first, groupId, "Renamed", "New description");
        assertEquals("Renamed", conversations.findById(second, groupId).toMap().get("name"));
        sqlFailure(() -> conversations.changeRole(first, groupId, first, "MEMBER"));
        conversations.changeRole(first, groupId, second, "ADMIN");
        conversations.addMember(second, groupId, outsider, 1, List.of(envelope(a), envelope(b), envelope(c)));
        assertTrue(messages.findHistory(outsider, groupId, 50, null).isEmpty());
        messages.sendEncrypted(second, groupId, payload(2));
        assertEquals(1, messages.findHistory(outsider, groupId, 50, null).size());
        assertEquals("42501", sqlFailure(() -> new GroupKeyRepository(repositoryFactory).findForDevice(outsider, c, groupId, 1)).getSQLState());
        conversations.rotateKey(first, groupId, 2, List.of(envelope(a), envelope(b), envelope(c)));
        assertEquals(3, new GroupKeyRepository(repositoryFactory).findCurrentVersion(groupId));
    }

    @Test void hidingManyMessagesIsAtomicAndOnlyAffectsTheActor() throws Exception {
        long direct = id(conversations.createDirect(first, second).toMap());
        long one = id(messages.send(first, direct, "First").toMap());
        long two = id(messages.send(second, direct, "Second").toMap());
        long other = id(conversations.createDirect(first, outsider).toMap());
        long wrong = id(messages.send(first, other, "Other conversation").toMap());
        sqlFailure(() -> messages.hideMany(first, direct, List.of(one, wrong)));
        assertEquals(2, messages.findHistory(first, direct, 50, null).size());
        sqlFailure(() -> messages.hideMany(outsider, direct, List.of(one)));
        messages.hideMany(first, direct, List.of(one, one, two));
        messages.hideMany(first, direct, List.of(one, two));
        assertTrue(messages.findHistory(first, direct, 50, null).isEmpty());
        assertEquals(2, messages.findHistory(second, direct, 50, null).size());
    }
}
