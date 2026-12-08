package com.chatsystem.shared.remote;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.model.FriendRequest;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.FriendRequestStatus;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.SocialService;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.beans.Observable;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public final class RemoteSocialService extends RemoteService implements SocialService {
    private final Map<Long, UserAccount> users = new ConcurrentHashMap<>();
    private final java.util.concurrent.atomic.AtomicLong refreshRevision = new java.util.concurrent.atomic.AtomicLong();
    private final ObservableList<UserAccount> friends = people();
    private final ObservableList<UserAccount> discoverable = people();
    private final ObservableList<UserAccount> blocked = people();
    private final ObservableList<FriendRequest> incoming = requests();
    private final ObservableList<FriendRequest> outgoing = requests();
    private final ObservableList<UserAccount> friendsView = FXCollections.unmodifiableObservableList(friends);
    private final ObservableList<UserAccount> discoverableView = FXCollections.unmodifiableObservableList(discoverable);
    private final ObservableList<UserAccount> blockedView = FXCollections.unmodifiableObservableList(blocked);
    private final ObservableList<FriendRequest> incomingView = FXCollections.unmodifiableObservableList(incoming);
    private final ObservableList<FriendRequest> outgoingView = FXCollections.unmodifiableObservableList(outgoing);

    public RemoteSocialService(ApiClient client, Supplier<String> token, Consumer<Runnable> publish) {
        super(client, token, publish);
    }

    public void refresh() throws IOException {
        long revision = refreshRevision.incrementAndGet();
        Scope scope = sessionScope();
        Map<String, Object> state = request(scope, "SOCIAL_STATE", Map.of());
        try {
            List<UserAccount> accounts = new ArrayList<>();
            for (Object value : list(state, "users")) accounts.add(RemoteAuthService.mapUser(object(value)));
            List<Long> friendIds = ids(list(state, "friendIds"));
            List<Long> discoverableIds = ids(list(state, "discoverableIds"));
            List<Long> blockedIds = ids(list(state, "blockedIds"));
            List<FriendRequest> received = mapRequests(list(state, "incomingRequests"));
            List<FriendRequest> sent = mapRequests(list(state, "outgoingRequests"));
            apply(scope, () -> {
                if (revision != refreshRevision.get()) return;
                for (UserAccount account : accounts) rememberUser(account);
                replacePeople(friends, friendIds);
                replacePeople(discoverable, discoverableIds);
                replacePeople(blocked, blockedIds);
                replaceRequests(incoming, received);
                replaceRequests(outgoing, sent);
            });
        } catch (RuntimeException e) {
            throw new IOException("Backend trả trạng thái bạn bè không hợp lệ.", e);
        }
    }

    // Called on the publishing thread for peers and group members as well as SOCIAL_STATE.
    public UserAccount rememberUser(UserAccount account) {
        UserAccount existing = users.putIfAbsent(account.getId(), account);
        if (existing == null) return account;
        RemoteData.updateUser(existing, account);
        return existing;
    }

    @Override public Optional<UserAccount> findUser(long userId) { return Optional.ofNullable(users.get(userId)); }
    @Override public ObservableList<UserAccount> getFriends() { return friendsView; }
    @Override public ObservableList<UserAccount> getDiscoverableUsers() { return discoverableView; }
    @Override public ObservableList<UserAccount> getBlockedUsers() { return blockedView; }
    @Override public ObservableList<FriendRequest> getIncomingRequests() { return incomingView; }
    @Override public ObservableList<FriendRequest> getOutgoingRequests() { return outgoingView; }

    @Override public ValidationResult<FriendRequest> sendRequest(long userId) {
        try {
            Scope scope = sessionScope();
            FriendRequest result = mapRequest(request(scope, "FRIEND_SEND", Map.of("targetId", userId)));
            refresh();
            return ValidationResult.success(result);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    @Override public ValidationResult<Void> acceptRequest(long id) { return change("FRIEND_ACCEPT", "requestId", id); }
    @Override public ValidationResult<Void> rejectRequest(long id) { return change("FRIEND_REJECT", "requestId", id); }
    @Override public ValidationResult<Void> cancelRequest(long id) { return change("FRIEND_CANCEL", "requestId", id); }
    @Override public ValidationResult<Void> removeFriend(long id) { return change("FRIEND_REMOVE", "targetId", id); }
    @Override public ValidationResult<Void> blockUser(long id) { return change("BLOCK_USER", "targetId", id); }
    @Override public ValidationResult<Void> unblockUser(long id) { return change("UNBLOCK_USER", "targetId", id); }

    private ValidationResult<Void> change(String type, String field, long id) {
        try {
            request(sessionScope(), type, Map.of(field, id));
            refresh();
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    public void clear() {
        reset(() -> { friends.clear(); discoverable.clear(); blocked.clear(); incoming.clear(); outgoing.clear(); users.clear(); });
    }

    private FriendRequest mapRequest(Map<?, ?> data) {
        FriendRequest result = new FriendRequest(RemoteData.number(data, "id"), RemoteData.number(data, "senderId"),
                RemoteData.number(data, "receiverId"), RemoteData.instant(data, "createdAt"));
        FriendRequestStatus status = FriendRequestStatus.valueOf((String) data.get("status"));
        if (status != FriendRequestStatus.PENDING) result.respond(status, Instant.parse((String) data.get("respondedAt")));
        return result;
    }

    private List<FriendRequest> mapRequests(List<?> values) throws IOException {
        List<FriendRequest> result = new ArrayList<>();
        for (Object value : values) result.add(mapRequest(object(value)));
        return result;
    }

    private List<Long> ids(List<?> values) {
        return values.stream().map(value -> ((Number) value).longValue()).toList();
    }

    private void replacePeople(ObservableList<UserAccount> target, List<Long> ids) {
        List<UserAccount> next = ids.stream().map(users::get).toList();
        if (next.contains(null)) throw new IllegalArgumentException("Missing user in social state");
        if (!target.equals(next)) target.setAll(next);
    }

    private void replaceRequests(ObservableList<FriendRequest> target, List<FriendRequest> next) {
        List<FriendRequest> merged = new ArrayList<>();
        for (FriendRequest item : next) {
            FriendRequest existing = target.stream().filter(value -> value.getId() == item.getId()).findFirst().orElse(null);
            if (existing == null) existing = item;
            else if (existing.getStatus() != item.getStatus() && item.getStatus() != FriendRequestStatus.PENDING)
                existing.respond(item.getStatus(), item.getRespondedAt());
            // SOCIAL_STATE may include request history; these lists drive pending actions.
            if (existing.getStatus() == FriendRequestStatus.PENDING) merged.add(existing);
        }
        if (!target.equals(merged)) target.setAll(merged);
    }

    private static ObservableList<UserAccount> people() {
        return FXCollections.observableArrayList(user -> new Observable[]{user.onlineProperty(), user.displayNameProperty(), user.usernameProperty()});
    }
    private static ObservableList<FriendRequest> requests() {
        return FXCollections.observableArrayList(request -> new Observable[]{request.statusProperty()});
    }
}
