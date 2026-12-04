package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.chatsystem.backend.model.ConversationInfo;
import com.chatsystem.backend.model.DeviceInfo;
import com.chatsystem.backend.model.GroupRole;
import com.chatsystem.backend.model.KeyEnvelope;
import com.chatsystem.backend.model.UserAccount;
import com.chatsystem.backend.repository.ConversationRepository;
import com.chatsystem.backend.repository.DeviceRepository;
import com.chatsystem.backend.repository.GroupKeyRepository;
import com.chatsystem.backend.repository.SocialRepository;

public class GroupService {
    private final ConversationRepository conversations;
    private final SessionService sessions;
    private final DeviceRepository devices;
    private final GroupKeyRepository keys;
    private final SocialRepository social;

    public GroupService(ConversationRepository conversations, SessionService sessions) {
        this(conversations, sessions, null, null);
    }

    public GroupService(ConversationRepository conversations, SessionService sessions,
                        DeviceRepository devices, GroupKeyRepository keys) {
        this(conversations, sessions, devices, keys, null);
    }

    public GroupService(ConversationRepository conversations, SessionService sessions,
                        DeviceRepository devices, GroupKeyRepository keys, SocialRepository social) {
        this.conversations = conversations;
        this.sessions = sessions;
        this.devices = devices;
        this.keys = keys;
        this.social = social;
    }

    public ConversationInfo createGroup(String token, String name, String description,
                                         List<Long> memberIds) throws SQLException {
        UserAccount user = requireUser(token);
        validateName(name);
        List<Long> selected = selectedMembers(user.getId(), memberIds);
        return conversations.createGroup(user.getId(), name.strip(), description, selected);
    }

    public ConversationInfo createEncryptedGroup(String token, String name, String description,
                                                  List<Long> memberIds, List<KeyEnvelope> envelopes) throws SQLException {
        UserAccount user = requireUser(token);
        long deviceId = sessions.requireVerifiedDevice(token);
        validateName(name);
        List<Long> selected = selectedMembers(user.getId(), memberIds);
        List<Long> recipients = new ArrayList<>(selected);
        recipients.add(user.getId());
        validateEnvelopes(recipients, envelopes, deviceId);
        return conversations.createGroup(user.getId(), name.strip(), description, selected, envelopes);
    }

    public void updateGroup(String token, long groupId, String name, String description) throws SQLException {
        UserAccount user = requireUser(token);
        requireAdmin(user.getId(), groupId);
        validateName(name);
        conversations.updateGroup(user.getId(), groupId, name.strip(), description);
    }

    public void addMember(String token, long groupId, long userId, int expectedVersion,
                          List<KeyEnvelope> next) throws SQLException {
        UserAccount user = requireUser(token);
        ConversationInfo group = requireAdmin(user.getId(), groupId);
        validateTarget(user.getId(), userId);
        List<Long> recipients = memberIds(user.getId(), groupId);
        if (recipients.contains(userId)) {
            throw new SQLException("User is already a current member.", "23505");
        }
        recipients.add(userId);
        validateKeyChange(token, groupId, group, expectedVersion, recipients, next);
        conversations.addMember(user.getId(), groupId, userId, expectedVersion, next);
    }

    public void removeMember(String token, long groupId, long userId, int expectedVersion,
                             List<KeyEnvelope> next) throws SQLException {
        UserAccount user = requireUser(token);
        ConversationInfo group = requireAdmin(user.getId(), groupId);
        validateTarget(user.getId(), userId);
        List<Long> recipients = memberIds(user.getId(), groupId);
        if (!recipients.remove(userId)) {
            throw new IllegalArgumentException("Target is not a current group member.");
        }
        // Validate against the remaining users, excluding every device of the removed member.
        validateKeyChange(token, groupId, group, expectedVersion, recipients, next);
        conversations.removeMember(user.getId(), groupId, userId, expectedVersion, next);
    }

    public void changeRole(String token, long groupId, long targetId, GroupRole role) throws SQLException {
        UserAccount user = requireUser(token);
        requireAdmin(user.getId(), groupId);
        if (targetId <= 0 || role == null) {
            throw new IllegalArgumentException("Choose a valid member and group role.");
        }
        List<Map<String, Object>> members = conversations.findMembers(user.getId(), groupId);
        Map<String, Object> target = null;
        int admins = 0;
        for (Map<String, Object> member : members) {
            if (((Number) member.get("userId")).longValue() == targetId) target = member;
            if ("ADMIN".equals(member.get("role"))) admins++;
        }
        if (target == null) {
            throw new IllegalArgumentException("Target is not a current group member.");
        }
        if (role == GroupRole.MEMBER && "ADMIN".equals(target.get("role")) && admins <= 1) {
            throw new IllegalArgumentException("Keep at least one group admin.");
        }
        // SQL checks the last-admin constraint again at commit, including concurrent changes.
        conversations.changeRole(user.getId(), groupId, targetId, role.name());
    }

    public void rotateKey(String token, long groupId, int expectedVersion,
                          List<KeyEnvelope> next) throws SQLException {
        UserAccount user = requireUser(token);
        ConversationInfo group = requireAdmin(user.getId(), groupId);
        requireEncryptedGroup(group);
        validateKeyChange(token, groupId, group, expectedVersion, memberIds(user.getId(), groupId), next);
        conversations.rotateKey(user.getId(), groupId, expectedVersion, next);
    }

    public int getCurrentKeyVersion(String token, long groupId) throws SQLException {
        UserAccount user = requireUser(token);
        requireEncryptedGroup(requireGroup(user.getId(), groupId));
        sessions.requireVerifiedDevice(token);
        requireKeys();
        return keys.findCurrentVersion(groupId);
    }

    public KeyEnvelope getKeyEnvelope(String token, long groupId, int version) throws SQLException {
        UserAccount user = requireUser(token);
        requireEncryptedGroup(requireGroup(user.getId(), groupId));
        if (version <= 0) {
            throw new IllegalArgumentException("Key version must be positive.");
        }
        long deviceId = sessions.requireVerifiedDevice(token);
        requireKeys();
        return keys.findForDevice(user.getId(), deviceId, groupId, version);
    }

    public List<DeviceInfo> getDevices(String token, List<Long> userIds, Long groupId) throws SQLException {
        UserAccount user = requireUser(token);
        sessions.requireVerifiedDevice(token);
        if (userIds == null) {
            throw new IllegalArgumentException("User IDs are required.");
        }
        Set<Long> selected = new LinkedHashSet<>();
        for (Long id : userIds) {
            if (id == null || id <= 0) throw new IllegalArgumentException("Invalid user ID.");
            selected.add(id);
        }
        Set<Long> allowed = new LinkedHashSet<>();
        allowed.add(user.getId());
        boolean canAdd = groupId == null;
        if (groupId != null) {
            requireGroup(user.getId(), groupId);
            for (Map<String, Object> member : conversations.findMembers(user.getId(), groupId)) {
                long id = ((Number) member.get("userId")).longValue();
                allowed.add(id);
                if (id == user.getId() && "ADMIN".equals(member.get("role"))) canAdd = true;
            }
        }
        if (canAdd && !allowed.containsAll(selected)) {
            if (social == null) throw new IllegalStateException("Social repository is not configured.");
            for (var account : social.findDiscoverableUsers(user.getId())) allowed.add(account.getId());
        }
        if (!allowed.containsAll(selected)) {
            throw new SQLException("Device lookup is outside the permitted user scope.", "42501");
        }
        if (devices == null) throw new IllegalStateException("Device repository is not configured.");
        return devices.findActiveDevices(new ArrayList<>(selected));
    }

    private List<Long> selectedMembers(long actorId, List<Long> memberIds) {
        if (memberIds == null) {
            throw new IllegalArgumentException("Select at least one other group member.");
        }
        Set<Long> selected = new LinkedHashSet<>();
        for (Long memberId : memberIds) {
            if (memberId == null || memberId <= 0) {
                throw new IllegalArgumentException("Invalid group member ID.");
            }
            if (memberId != actorId) {
                selected.add(memberId);
            }
        }
        if (selected.isEmpty()) {
            throw new IllegalArgumentException("Select at least one other group member.");
        }
        return new ArrayList<>(selected);
    }

    public List<Map<String, Object>> getMembers(String token, long groupId) throws SQLException {
        UserAccount user = requireUser(token);
        requireGroup(user.getId(), groupId);
        return conversations.findMembers(user.getId(), groupId);
    }

    private ConversationInfo requireGroup(long actorId, long groupId) throws SQLException {
        if (groupId <= 0) {
            throw new IllegalArgumentException("Invalid group ID.");
        }
        ConversationInfo group = conversations.findById(actorId, groupId);
        if (group == null) {
            throw new SQLException("Current membership is required.", "42501");
        }
        if (!"GROUP".equals(group.getType())) {
            throw new IllegalArgumentException("Choose a group conversation.");
        }
        return group;
    }

    private ConversationInfo requireAdmin(long actorId, long groupId) throws SQLException {
        ConversationInfo group = requireGroup(actorId, groupId);
        for (Map<String, Object> member : conversations.findMembers(actorId, groupId)) {
            if (((Number) member.get("userId")).longValue() == actorId && "ADMIN".equals(member.get("role"))) {
                return group;
            }
        }
        throw new SQLException("Only a current group admin can perform this action.", "42501");
    }

    private List<Long> memberIds(long actorId, long groupId) throws SQLException {
        List<Long> result = new ArrayList<>();
        for (Map<String, Object> member : conversations.findMembers(actorId, groupId)) {
            result.add(((Number) member.get("userId")).longValue());
        }
        return result;
    }

    private void validateKeyChange(String token, long groupId, ConversationInfo group, int expectedVersion,
                                   List<Long> recipients, List<KeyEnvelope> envelopes) throws SQLException {
        if (!"E2EE".equals(group.getEncryptionMode())) {
            if (expectedVersion != 0 || (envelopes != null && !envelopes.isEmpty())) {
                throw new IllegalArgumentException("An unencrypted group does not use key envelopes.");
            }
            return;
        }
        long deviceId = sessions.requireVerifiedDevice(token);
        if (expectedVersion < 1 || expectedVersion == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid expected key version.");
        }
        requireKeys();
        if (keys.findCurrentVersion(groupId) != expectedVersion) {
            throw new SQLException("Group key version has changed. Reload the group.", "23505");
        }
        validateEnvelopes(recipients, envelopes, deviceId);
    }

    private void validateEnvelopes(List<Long> recipients, List<KeyEnvelope> envelopes, long actorDeviceId) throws SQLException {
        if (envelopes == null || envelopes.isEmpty()) {
            throw new IllegalArgumentException("Key envelopes are required.");
        }
        Set<Long> provided = new LinkedHashSet<>();
        for (KeyEnvelope envelope : envelopes) {
            if (envelope == null || envelope.getDeviceId() <= 0 || envelope.getWrappedKey() == null
                    || envelope.getWrappedKey().length == 0 || !provided.add(envelope.getDeviceId())) {
                throw new IllegalArgumentException("Each device needs one nonempty key envelope.");
            }
        }
        if (devices == null) {
            throw new IllegalStateException("Device repository is not configured.");
        }
        List<DeviceInfo> active = devices.findActiveDevices(recipients);
        Set<Long> owners = new LinkedHashSet<>();
        Set<Long> required = new LinkedHashSet<>();
        for (DeviceInfo device : active) {
            owners.add(device.getUserId());
            required.add(device.getDeviceId());
        }
        if (!owners.equals(new LinkedHashSet<>(recipients))) {
            throw new IllegalArgumentException("Every member needs an active account and device.");
        }
        if (!provided.equals(required) || !provided.contains(actorDeviceId)) {
            throw new IllegalArgumentException("Key envelopes must match all devices of the resulting group members.");
        }
        // The repository validates this set again while locking the group and member accounts.
    }

    private void validateName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > 150) {
            throw new IllegalArgumentException("Group name must contain 1 to 150 characters.");
        }
    }

    private void validateTarget(long actorId, long targetId) {
        if (targetId <= 0 || targetId == actorId) {
            throw new IllegalArgumentException("Choose another valid account.");
        }
    }

    private void requireEncryptedGroup(ConversationInfo group) {
        if (!"E2EE".equals(group.getEncryptionMode())) {
            throw new IllegalArgumentException("Choose an encrypted group conversation.");
        }
    }

    private void requireKeys() {
        if (keys == null) {
            throw new IllegalStateException("Group key repository is not configured.");
        }
    }

    private UserAccount requireUser(String token) throws SQLException {
        UserAccount user = sessions.requireUser(token);
        if (user == null) {
            throw new SecurityException("Invalid or expired session token.");
        }
        return user;
    }
}
