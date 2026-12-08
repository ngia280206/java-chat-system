package com.chatsystem.shared.remote;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.ConversationType;
import com.chatsystem.shared.model.status.GroupRole;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.GroupService;
import com.chatsystem.shared.validation.ValidationError;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

public final class RemoteGroupService extends RemoteService implements GroupService {
    private final RemoteSocialService social;
    private final RemoteChatService chat;
    private final ObservableList<Conversation> groups;
    private final ObservableList<GroupInvitation> invitations = FXCollections.unmodifiableObservableList(FXCollections.observableArrayList());
    private final Map<Long, ObservableList<ConversationMember>> members = new ConcurrentHashMap<>();
    private final Map<Long, ObservableList<ConversationMember>> memberViews = new ConcurrentHashMap<>();

    public RemoteGroupService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish) {
        this(client, token, publish, new RemoteSocialService(client, token, publish));
    }
    private RemoteGroupService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish, RemoteSocialService social) {
        this(client, token, publish, social, new RemoteChatService(client, token, social, publish));
    }
    public RemoteGroupService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish,
                              RemoteSocialService social, RemoteChatService chat) {
        super(client, token, publish);
        this.social = social;
        this.chat = chat;
        groups = FXCollections.unmodifiableObservableList(new FilteredList<>(chat.getConversations(),
                conversation -> conversation.getType() == ConversationType.GROUP));
    }

    @Override public ObservableList<Conversation> getGroups() { return groups; }
    @Override public ObservableList<GroupInvitation> getInvitations() { return invitations; }
    @Override public ObservableList<ConversationMember> getMembers(long id) {
        return memberViews.computeIfAbsent(id, key -> FXCollections.unmodifiableObservableList(
                members.computeIfAbsent(key, ignored -> memberList())));
    }
    private ObservableList<ConversationMember> memberList() {
        return FXCollections.observableArrayList(member -> new javafx.beans.Observable[] { member.roleProperty() });
    }

    public void refresh() throws IOException {
        chat.refreshConversations();
        refreshCachedMembers();
    }

    public void refreshCachedMembers() throws IOException {
        for (long id : List.copyOf(members.keySet())) {
            try { refreshMembers(id); }
            catch (RemoteException e) {
                if (!"FORBIDDEN".equals(e.getCode())) throw e;
                Scope scope = sessionScope();
                apply(scope, () -> {
                    var cached = members.get(id);
                    if (cached != null) cached.clear();
                });
            }
        }
    }

    @Override public void refreshMembers(long id) throws IOException {
        Scope scope = sessionScope();
        List<ConversationMember> next = new ArrayList<>();
        List<UserAccount> accounts = new ArrayList<>();
        for (Object value : list(request(scope, "GROUP_MEMBERS", Map.of("groupId", id)), "members")) {
            Map<?, ?> data = object(value);
            next.add(mapMember(data));
            accounts.add(RemoteAuthService.mapUser(object(data.get("user"))));
        }
        apply(scope, () -> {
            for (UserAccount user : accounts) {
                social.findUser(user.getId()).ifPresent(existing -> user.setOnline(existing.isOnline()));
                social.rememberUser(user);
            }
            ObservableList<ConversationMember> target = members.computeIfAbsent(id, key -> memberList());
            List<ConversationMember> merged = new ArrayList<>();
            for (ConversationMember item : next) {
                ConversationMember existing = target.stream().filter(member -> member.getUserId() == item.getUserId()).findFirst().orElse(null);
                if (existing == null) existing = item;
                else { existing.setRole(item.getRole()); existing.setLeftAt(item.getLeftAt()); }
                merged.add(existing);
            }
            if (!target.equals(merged)) target.setAll(merged);
        });
    }

    @Override public ValidationResult<Conversation> createGroup(String name, String description, List<Long> memberIds) {
        try {
            Scope scope = sessionScope();
            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("name", name); payload.put("description", description); payload.put("memberIds", memberIds);
            payload.put("encryptionMode", "E2EE");
            payload.put("envelopes", chat.devices().envelopes(this, scope, null, memberIds, true));
            Map<String, Object> data = request(scope, "GROUP_CREATE", payload);
            AtomicReference<Conversation> result = new AtomicReference<>(RemoteData.conversation(data));
            apply(scope, () -> result.set(chat.rememberConversation(data)));
            return ValidationResult.success(result.get());
        } catch (GeneralSecurityException | IOException | RuntimeException e) { return failure(e); }
    }

    private ConversationMember mapMember(Map<?, ?> data) {
        ConversationMember member = new ConversationMember(RemoteData.number(data, "conversationId"), RemoteData.number(data, "userId"),
                GroupRole.valueOf((String) data.get("role")), RemoteData.instant(data, "joinedAt"));
        if (data.get("leftAt") != null) member.setLeftAt(RemoteData.instant(data, "leftAt"));
        return member;
    }

    @Override public boolean usesDirectMembership() { return true; }

    @Override public ValidationResult<String> deviceIdentity() {
        try { return ValidationResult.success(chat.devices().identity(this, sessionScope())); }
        catch (GeneralSecurityException | IOException | RuntimeException e) { return failure(e); }
    }
    @Override public ValidationResult<Conversation> createGroup(String name, String description) {
        return ValidationResult.failure(List.of(ValidationError.global("Select at least one initial member.")));
    }
    private <T> ValidationResult<T> unsupported() {
        return ValidationResult.failure(List.of(ValidationError.global("Chức năng quản trị nhóm này chưa khả dụng.")));
    }
    @Override public ValidationResult<Void> updateGroup(long id, String name, String description) {
        try {
            Scope scope = sessionScope();
            request(scope, "GROUP_UPDATE", Map.of("groupId", id, "name", name, "description", description == null ? "" : description));
            refreshAfterCommit(scope, id);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }
    @Override public ValidationResult<GroupInvitation> inviteMember(long id, long userId) { return unsupported(); }
    @Override public ValidationResult<Void> acceptInvitation(long id) { return unsupported(); }
    @Override public ValidationResult<Void> rejectInvitation(long id) { return unsupported(); }
    @Override public ValidationResult<Void> addMember(long id, long userId) {
        return changeMembership("GROUP_ADD_MEMBER", id, userId);
    }

    @Override public ValidationResult<Void> removeMember(long id, long userId) {
        return changeMembership("GROUP_REMOVE_MEMBER", id, userId);
    }

    @Override public ValidationResult<Void> rotateKey(long id) {
        return changeMembership("GROUP_ROTATE_KEY", id, null);
    }

    private ValidationResult<Void> changeMembership(String action, long id, Long target) {
        try {
            Scope scope = sessionScope();
            Conversation group = chat.withSession(scope.token(), () -> chat.requireConversation(chat.sessionScope(), id));
            Map<String, Object> payload = new HashMap<>();
            payload.put("groupId", id);
            if (target != null) payload.put("userId", target);
            int expected = 0;
            if (group.isEncrypted()) {
                expected = chat.devices().currentVersion(this, scope, id);
                var recipients = new LinkedHashSet<Long>();
                for (Object member : list(request(scope, "GROUP_MEMBERS", Map.of("groupId", id)), "members")) {
                    recipients.add(RemoteData.number(object(member), "userId"));
                }
                if ("GROUP_ADD_MEMBER".equals(action)) recipients.add(target);
                if ("GROUP_REMOVE_MEMBER".equals(action)) recipients.remove(target);
                payload.put("envelopes", chat.devices().envelopes(this, scope, id, recipients, false));
            }
            payload.put("expectedVersion", expected);
            request(scope, action, payload);
            if (target != null) refreshAfterCommit(scope, id);
            return ValidationResult.success(null);
        } catch (GeneralSecurityException | IOException | RuntimeException e) { return failure(e); }
    }
    @Override public ValidationResult<Void> leaveGroup(long id) { return unsupported(); }
    @Override public ValidationResult<Void> changeRole(long id, long userId, GroupRole role) {
        try {
            Scope scope = sessionScope();
            request(scope, "GROUP_ROLE", Map.of("groupId", id, "userId", userId, "role", role.name()));
            refreshAfterCommit(scope, id);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    private void refreshAfterCommit(Scope scope, long id) {
        try {
            chat.withSession(scope.token(), () -> { chat.refreshConversations(); return null; });
            if (members.containsKey(id) && chat.getConversationById(id) != null) {
                withSession(scope.token(), () -> { refreshMembers(id); return null; });
            }
        } catch (IOException | RuntimeException refreshFailure) {
            // The server confirmed the write. ClientSyncService retries the reads on its next poll.
        }
    }

    public void clear() {
        reset(() -> { members.values().forEach(List::clear); members.clear(); memberViews.clear(); });
    }
}
