package com.chatsystem.shared.remote;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.EntityResponder;
import com.chatsystem.shared.model.OrganizationalEntity;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.EntityService;
import com.chatsystem.shared.service.SocialService;
import com.chatsystem.shared.session.IdentityScope;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class RemoteEntityService extends RemoteService implements EntityService {
    private final IdentityScope identity = new IdentityScope();
    private final ObservableList<OrganizationalEntity> entities = FXCollections.observableArrayList();
    private final ObservableList<EntityResponder> responders = FXCollections.observableArrayList();
    private final ObservableList<OrganizationalEntity> entityView = FXCollections.unmodifiableObservableList(entities);
    private final ObservableList<EntityResponder> responderView = FXCollections.unmodifiableObservableList(responders);
    private final ReadOnlyIntegerWrapper revision = new ReadOnlyIntegerWrapper();
    private final AtomicLong requests = new AtomicLong();
    private final LongSupplier currentUserId;
    private final SocialService social;
    private final Map<Long, UserAccount> responderAccounts = new HashMap<>();
    private final Map<Long, UserAccount> adminAccounts = new HashMap<>();
    private volatile long actingEntityId;
    private Directory directory = new Directory(List.of(), Set.of(), List.of());
    private Consumer<Map<?, ?>> conversationChanged = ignored -> {};

    private record Directory(List<Map<?, ?>> entities, Set<Long> represented, List<Map<?, ?>> responders) {}

    public RemoteEntityService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish,
                               LongSupplier currentUserId, SocialService social) {
        super(client, token, publish);
        this.currentUserId = currentUserId;
        this.social = social;
        identity.entityIdProperty().addListener((observable, before, after) -> {
            actingEntityId = after.longValue();
            requests.incrementAndGet();
        });
    }

    void onConversationChanged(Consumer<Map<?, ?>> listener) { conversationChanged = listener; }
    long actingEntityId() { return actingEntityId; }

    List<Map<?, ?>> conversations(String token, long acting) throws IOException {
        return withSession(token, () -> refreshState(sessionScope(), acting));
    }

    private List<Map<?, ?>> refreshState(Scope scope, long acting) throws IOException {
        long requestId = requests.incrementAndGet();
        Map<String, Object> state;
        try {
            state = request(scope, "ENTITY_STATE", scoped(acting));
        } catch (RemoteException denied) {
            if (acting != 0 && "FORBIDDEN".equals(denied.getCode())) {
                apply(scope, () -> { if (actingEntityId == acting) identity.select(0); });
            }
            throw denied;
        }
        var next = new Directory(items(state, "entities"), items(state, "representedEntities").stream()
                .map(item -> RemoteData.number(item, "id")).collect(Collectors.toUnmodifiableSet()),
                items(state, "responders"));
        List<Map<?, ?>> threads = items(state, "conversations");
        apply(scope, () -> {
            if (requests.get() == requestId && actingEntityId == acting && !directory.equals(next)) {
                applyDirectory(next);
            }
        });
        return threads;
    }

    public ValidationResult<Void> refresh() {
        try {
            refreshState(sessionScope(), actingEntityId);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException error) {
            return failure(error);
        }
    }

    public ValidationResult<Void> loadAdministration() {
        try {
            Scope scope = sessionScope();
            List<UserAccount> users = new ArrayList<>();
            int pageSize = 100;
            for (int page = 0; ; page++) {
                List<Map<?, ?>> batch = items(request(scope, "ADMIN_USERS", Map.of(
                        "sort", "NAME", "status", "ACTIVE", "page", page, "pageSize", pageSize)), "users");
                for (var row : batch) users.add(RemoteAuthService.mapUser(row));
                if (batch.size() < pageSize) break;
            }
            refreshState(scope, 0);
            apply(scope, () -> {
                adminAccounts.clear();
                users.forEach(user -> adminAccounts.put(user.getId(), user));
                changed();
            });
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException error) {
            return failure(error);
        }
    }

    private static List<Map<?, ?>> items(Map<?, ?> data, String key) throws IOException {
        List<Map<?, ?>> result = new ArrayList<>();
        for (Object value : list(data, key)) result.add(object(value));
        return result;
    }

    private void applyDirectory(Directory next) {
        List<OrganizationalEntity> profiles = new ArrayList<>();
        for (var row : next.entities()) {
            var existing = find(RemoteData.number(row, "id"));
            profiles.add(profile(row, existing));
        }
        directory = next;
        if (!entities.equals(profiles)) entities.setAll(profiles);
        List<EntityResponder> members = new ArrayList<>();
        responderAccounts.clear();
        for (var row : next.responders()) {
            long userId = RemoteData.number(row, "userId");
            var member = new EntityResponder(RemoteData.number(row, "entityId"), userId);
            member.setOnDuty(Boolean.TRUE.equals(row.get("onDuty")));
            members.add(member);
            var user = new UserAccount(userId, "", Objects.toString(row.get("displayName"), "Account #" + userId),
                    "", "", UserStatus.ACTIVE, Instant.EPOCH);
            user.setOnline(Boolean.TRUE.equals(row.get("online")));
            responderAccounts.put(userId, user);
        }
        responders.setAll(members);
        if (actingEntityId != 0 && !represents(actingEntityId)) identity.select(0);
        changed();
    }

    private static OrganizationalEntity profile(Map<?, ?> row, OrganizationalEntity existing) {
        long id = RemoteData.number(row, "id");
        String name = Objects.toString(row.get("displayName"), "");
        String identifier = Objects.toString(row.get("identifier"), "");
        String description = Objects.toString(row.get("description"), "");
        boolean enabled = Boolean.TRUE.equals(row.get("enabled"));
        var entity = existing == null
                ? new OrganizationalEntity(UserAccount.organizational(id, name, identifier, description), enabled)
                : existing;
        entity.getAccount().updateProfile(name, identifier, description);
        String avatar = Objects.toString(row.get("avatarRef"), "");
        entity.getAccount().setAvatar(isWebAvatar(avatar) ? avatar : "");
        entity.setEnabled(enabled);
        return entity;
    }

    private void changed() { revision.set(revision.get() + 1); }

    @Override public boolean isAvailable() { return true; }
    @Override public IdentityScope scope() { return identity; }
    @Override public ReadOnlyIntegerProperty revisionProperty() { return revision.getReadOnlyProperty(); }
    @Override public ObservableList<OrganizationalEntity> getEntities() { return entityView; }
    @Override public ObservableList<EntityResponder> getResponders() { return responderView; }
    @Override public List<UserAccount> users() { return List.copyOf(adminAccounts.values()); }
    @Override public List<OrganizationalEntity> discoverableEntities() {
        return actingEntityId == 0 ? entities.stream().filter(OrganizationalEntity::isEnabled).toList() : List.of();
    }
    @Override public boolean represents(long entityId) { return directory.represented().contains(entityId); }
    @Override public boolean isOnDuty(long entityId) {
        long userId = currentUserId.getAsLong();
        return responders.stream().anyMatch(row -> row.getEntityId() == entityId && row.getUserId() == userId && row.isOnDuty());
    }
    @Override public boolean isEntityAvailable(long entityId) {
        return directory.entities().stream().anyMatch(row -> RemoteData.number(row, "id") == entityId
                && Boolean.TRUE.equals(row.get("available")));
    }
    @Override public boolean isOnline(long id) {
        UserAccount user = responderAccounts.get(id);
        return user != null && user.isOnline();
    }
    @Override public String userName(long id) {
        if (id == 0) return "Unassigned";
        UserAccount user = responderAccounts.get(id);
        if (user == null && social != null) user = social.findUser(id).orElse(null);
        return user == null ? "Account #" + id : user.getDisplayName();
    }
    @Override public List<UserAccount> eligibleResponders(long entityId) {
        return responders.stream().filter(row -> row.getEntityId() == entityId && row.isOnDuty() && isOnline(row.getUserId()))
                .map(row -> responderAccounts.get(row.getUserId())).toList();
    }

    @Override public boolean canAccess(Conversation thread) {
        long userId = currentUserId.getAsLong();
        return userId != 0 && thread.getEntityId() != 0 && (actingEntityId == 0
                ? thread.getRequesterId() == userId
                : thread.getEntityId() == actingEntityId && represents(actingEntityId) && thread.getAssignedResponderId() == userId);
    }
    @Override public boolean canReply(Conversation thread) {
        var entity = find(thread.getEntityId());
        return canAccess(thread) && entity != null && entity.isEnabled()
                && (actingEntityId == 0 || "ASSIGNED".equals(thread.getAssignmentStatus()));
    }
    @Override public boolean canManage(Conversation thread) {
        return actingEntityId != 0 && canReply(thread);
    }

    @Override public ValidationResult<OrganizationalEntity> save(long id, String name, String identifier,
                                                                 String description, String avatar, boolean enabled) {
        try {
            if (avatar != null && !avatar.isBlank() && !isWebAvatar(avatar.strip())) {
                return ValidationResult.failure(List.of(com.chatsystem.shared.validation.ValidationError
                        .field("avatarRef", "Enter an HTTP or HTTPS image URL.")));
            }
            Scope scope = sessionScope();
            Map<String, Object> payload = new HashMap<>(Map.of("displayName", name.strip(), "identifier", identifier.strip(), "enabled", enabled));
            if (id != 0) payload.put("id", id);
            payload.put("description", description);
            payload.put("avatarRef", avatar == null ? null : avatar.strip());
            var data = request(scope, "ENTITY_SAVE", payload);
            var saved = profile(data, null);
            apply(scope, () -> {
                var existing = find(saved.getId());
                if (existing == null) entities.add(saved);
                else profile(data, existing);
                changed();
            });
            refreshAfterWrite(scope);
            return ValidationResult.success(saved);
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    private static boolean isWebAvatar(String text) {
        try {
            var uri = java.net.URI.create(text);
            return uri.getHost() != null && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    @Override public ValidationResult<Void> addResponder(long id, long user) {
        return update("ENTITY_MEMBER_SET", Map.of("entityId", id, "userId", user, "present", true));
    }
    @Override public ValidationResult<Void> removeResponder(long id, long user) {
        return update("ENTITY_MEMBER_SET", Map.of("entityId", id, "userId", user, "present", false));
    }
    @Override public ValidationResult<Void> setDuty(long id, boolean duty) {
        return update("ENTITY_DUTY_SET", Map.of("entityId", id, "onDuty", duty));
    }

    private ValidationResult<Void> update(String operation, Map<String, Object> payload) {
        try {
            Scope scope = sessionScope();
            request(scope, operation, payload);
            refreshAfterWrite(scope);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    @Override public ValidationResult<Conversation> open(long entityId) {
        return changeConversation("ENTITY_OPEN", Map.of("entityId", entityId));
    }
    @Override public ValidationResult<Void> transfer(long id, long user) {
        return manageConversation("ENTITY_TRANSFER", Map.of("threadId", id, "targetUserId", user));
    }
    @Override public ValidationResult<Void> resolve(long id) {
        return manageConversation("ENTITY_RESOLVE", Map.of("threadId", id));
    }

    private ValidationResult<Void> manageConversation(String action, Map<String, Object> payload) {
        var result = changeConversation(action, payload);
        return result.isSuccess() ? ValidationResult.success(null) : ValidationResult.failure(result.errors());
    }

    private ValidationResult<Conversation> changeConversation(String action, Map<String, Object> fields) {
        try {
            Scope scope = sessionScope();
            long acting = actingEntityId;
            Map<String, Object> payload = new HashMap<>(scoped(acting));
            payload.putAll(fields);
            Map<String, Object> data = request(scope, action, payload);
            Conversation conversation = RemoteData.conversation(data);
            apply(scope, () -> { if (actingEntityId == acting) conversationChanged.accept(data); });
            return ValidationResult.success(conversation);
        } catch (IOException | RuntimeException error) { return failure(error); }
    }

    static Map<String, Object> scoped(long entityId) {
        return entityId == 0 ? Map.of() : Map.of("actingEntityId", entityId);
    }

    private void refreshAfterWrite(Scope scope) {
        // The server already committed the operation even if the refresh fails.
        try { refreshState(scope, actingEntityId); }
        catch (IOException | RuntimeException ignored) { /* The next poll or manual reload retries. */ }
    }

    public void clear() {
        requests.incrementAndGet();
        reset(() -> {
            identity.select(0);
            directory = new Directory(List.of(), Set.of(), List.of());
            entities.clear();
            responders.clear();
            responderAccounts.clear();
            adminAccounts.clear();
            changed();
        });
    }
}
