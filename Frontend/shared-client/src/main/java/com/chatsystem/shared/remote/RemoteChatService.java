package com.chatsystem.shared.remote;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.service.ChatService;
import com.chatsystem.shared.service.SocialService;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.beans.Observable;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public final class RemoteChatService extends RemoteService implements ChatService {
    private final SocialService social;
    private final RemoteDevices devices;
    private final LongSupplier currentUserId;
    private final ObservableList<Conversation> conversations = FXCollections.observableArrayList(conversation ->
            new Observable[]{conversation.nameProperty(), conversation.lastMessageAtProperty(), conversation.lastMessagePreviewProperty()});
    private final ObservableList<Conversation> conversationView = FXCollections.unmodifiableObservableList(conversations);
    private final Map<Long, Conversation> byId = new ConcurrentHashMap<>();
    private final Map<Long, UserAccount> peers = new ConcurrentHashMap<>();
    private final Map<Long, ObservableList<Message>> messages = new ConcurrentHashMap<>();
    private final Map<Long, ObservableList<Message>> messageViews = new ConcurrentHashMap<>();
    private final Map<Long, Long> cursors = new ConcurrentHashMap<>();
    private final Map<Long, Long> readThrough = new ConcurrentHashMap<>();
    private final Map<Long, Integer> unread = new ConcurrentHashMap<>();
    private final Map<Long, Set<Long>> hidden = new ConcurrentHashMap<>();
    private final Map<Long, Long> cleared = new ConcurrentHashMap<>();
    private final ReadOnlyObjectWrapper<Conversation> selected = new ReadOnlyObjectWrapper<>();
    private final ReadOnlyIntegerWrapper unreadCount = new ReadOnlyIntegerWrapper();
    private final AtomicLong selectionRevision = new AtomicLong();
    private final AtomicLong metadataRevision = new AtomicLong();
    private volatile long selectedId;

    public RemoteChatService(ApiClient client, Supplier<String> token, SocialService social, Consumer<Runnable> publish) {
        this(client, token, social, publish, () -> 0L);
    }

    public RemoteChatService(ApiClient client, Supplier<String> token, SocialService social,
                             Consumer<Runnable> publish, LongSupplier currentUserId) {
        this(client, token, social, publish, currentUserId, null);
    }

    public RemoteChatService(ApiClient client, Supplier<String> token, SocialService social, Consumer<Runnable> publish,
                             LongSupplier currentUserId, RemoteDevices devices) {
        super(client, token, publish);
        this.devices = devices;
        this.social = social;
        this.currentUserId = currentUserId;
    }

    Conversation getConversationById(long id) { return byId.get(id); }

    RemoteDevices devices() throws IOException {
        if (devices == null) throw new IOException("Device profile unavailable");
        return devices;
    }

    Conversation requireConversation(Scope scope, long id) throws IOException {
        Conversation conversation = byId.get(id);
        if (conversation == null) {
            refreshConversations(scope);
            conversation = byId.get(id);
        }
        if (conversation == null) throw new RemoteException("FORBIDDEN", "Hội thoại không còn khả dụng.");
        return conversation;
    }

    public void refresh() throws IOException {
        Scope scope = scope();
        List<Long> ids = refreshConversations(scope);
        for (long id : ids) fetchNew(scope, id);
    }

    public void refreshConversations() throws IOException { refreshConversations(scope()); }

    private List<Long> refreshConversations(Scope scope) throws IOException {
        long revision = metadataRevision.incrementAndGet();
        List<Map<?, ?>> data = new ArrayList<>();
        for (Object value : list(request(scope, "CONVERSATIONS", Map.of()), "conversations")) {
            Map<?, ?> item = object(value);
            RemoteData.conversation(item);
            data.add(item);
        }
        apply(scope, () -> {
            if (revision != metadataRevision.get()) return;
            Set<Long> retained = new HashSet<>();
            for (Map<?, ?> item : data) retained.add(rememberConversation(item).getId());
            conversations.removeIf(conversation -> !retained.contains(conversation.getId()));
            byId.keySet().removeIf(id -> !retained.contains(id));
            for (var entry : messages.entrySet()) if (!retained.contains(entry.getKey())) entry.getValue().clear();
            messages.keySet().removeIf(id -> !retained.contains(id));
            messageViews.keySet().removeIf(id -> !retained.contains(id));
            cursors.keySet().removeIf(id -> !retained.contains(id));
            readThrough.keySet().removeIf(id -> !retained.contains(id));
            unread.keySet().removeIf(id -> !retained.contains(id));
            if (selectedId != 0 && !retained.contains(selectedId)) clearSelection();
            updateUnread();
            sortConversations();
        });
        return data.stream().map(item -> RemoteData.number(item, "id")).toList();
    }

    // Invoked on the publishing thread, including after GROUP_CREATE.
    Conversation rememberConversation(Map<?, ?> data) {
        Conversation incoming = RemoteData.conversation(data);
        Conversation conversation = byId.putIfAbsent(incoming.getId(), incoming);
        if (conversation == null) {
            conversation = incoming;
            conversations.add(conversation);
        } else {
            if (!Objects.equals(conversation.getName(), incoming.getName())
                    || !Objects.equals(conversation.getDescription(), incoming.getDescription())) {
                conversation.updateDetails(incoming.getName(), incoming.getDescription());
            }
            // Parsed Instants have different identities even when the server data is unchanged.
            // Reassigning them invalidates list rows on every background poll.
            if (!Objects.equals(conversation.getLastMessagePreview(), incoming.getLastMessagePreview())
                    || !Objects.equals(conversation.getLastMessageAt(), incoming.getLastMessageAt())) {
                conversation.updatePreview(incoming.getLastMessagePreview(), incoming.getLastMessageAt());
            }
        }
        if (data.get("peer") instanceof Map<?, ?> peerData) {
            UserAccount peer = RemoteAuthService.mapUser(peerData);
            UserAccount known = social.findUser(peer.getId()).orElse(null);
            // Conversation peers do not carry presence; SOCIAL_STATE owns that property.
            if (known != null) peer = known;
            else if (social instanceof RemoteSocialService remote) peer = remote.rememberUser(peer);
            peers.put(conversation.getId(), peer);
        }
        return conversation;
    }

    private void fetchNew(Scope scope, long conversationId) throws IOException {
        long after = cursors.getOrDefault(conversationId, 0L);
        boolean more;
        do {
            Map<String, Object> page = request(scope, "MESSAGES",
                    Map.of("conversationId", conversationId, "afterSequence", after, "limit", 200));
            List<Message> next = mapMessages(scope, conversationId, page);
            more = Boolean.TRUE.equals(page.get("more"));
            long last = next.stream().mapToLong(Message::getSequence).max().orElse(after);
            if (more && last <= after) throw new IOException("Backend trả cursor không tiến lên.");
            long cursor = last;
            apply(scope, () -> {
                if (!byId.containsKey(conversationId)) return;
                merge(conversationId, next);
                cursors.merge(conversationId, cursor, Math::max);
                if (selectedId == conversationId) readThrough.put(conversationId, cursors.get(conversationId));
                updateUnread();
            });
            after = last;
        } while (more);
    }

    @Override public ObservableList<Conversation> getConversations() { return conversationView; }
    @Override public ObservableList<Message> getMessages(long id) {
        return messageViews.computeIfAbsent(id, key -> FXCollections.unmodifiableObservableList(messageList(key)));
    }
    private ObservableList<Message> messageList(long id) {
        return messages.computeIfAbsent(id, key -> FXCollections.observableArrayList());
    }
    @Override public Conversation getSelectedConversation() { return selected.get(); }
    @Override public ReadOnlyObjectProperty<Conversation> selectedConversationProperty() { return selected.getReadOnlyProperty(); }
    @Override public int getUnreadCount() { return unreadCount.get(); }
    @Override public ReadOnlyIntegerProperty unreadCountProperty() { return unreadCount.getReadOnlyProperty(); }
    @Override public Optional<UserAccount> directPeer(long id) { return Optional.ofNullable(peers.get(id)); }
    @Override public boolean isUnread(long id) { return unread.getOrDefault(id, 0) > 0; }

    @Override public ValidationResult<Void> selectConversation(long id) {
        long revision = selectionRevision.incrementAndGet();
        try {
            Scope scope = scope();
            if (!byId.containsKey(id)) refreshConversations(scope);
            if (!byId.containsKey(id)) throw new IOException("Hội thoại không còn khả dụng.");
            try {
                reloadHistory(scope, id);
            } catch (RemoteException denied) {
                if ("FORBIDDEN".equals(denied.getCode())) forgetConversation(scope, id);
                throw denied;
            }
            apply(scope, () -> {
                if (selectionRevision.get() != revision) return;
                selectedId = id;
                selected.set(byId.get(id));
                readThrough.put(id, cursors.getOrDefault(id, 0L));
                updateUnread();
            });
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    private void forgetConversation(Scope scope, long id) {
        apply(scope, () -> {
            Conversation conversation = byId.remove(id);
            if (conversation != null) conversations.remove(conversation);
            messageList(id).clear();
            cursors.remove(id);
            readThrough.remove(id);
            unread.remove(id);
            if (selectedId == id) clearSelection();
            updateUnread();
        });
    }

    @Override public void clearSelection() {
        selectionRevision.incrementAndGet();
        selectedId = 0;
        selected.set(null);
    }

    @Override public ValidationResult<Conversation> startConversation(long recipientId) {
        try {
            Scope scope = scope();
            Map<String, Object> data = request(scope, "DIRECT_OPEN", Map.of("targetId", recipientId));
            AtomicReference<Conversation> result = new AtomicReference<>(RemoteData.conversation(data));
            apply(scope, () -> { result.set(rememberConversation(data)); sortConversations(); });
            return ValidationResult.success(result.get());
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    @Override public ValidationResult<Message> sendMessage(long id, String content) {
        if (content == null || content.isBlank()) return ValidationResult.failure(List.of(
                com.chatsystem.shared.validation.ValidationError.global("Message content is required.")));
        try {
            Scope scope = scope();
            boolean encrypted = requireConversation(scope, id).isEncrypted();
            Map<String, Object> sent = encrypted
                    ? request(scope, "MESSAGE_SEND_ENCRYPTED", devices().encrypt(this, scope, id, content))
                    : request(scope, "MESSAGE_SEND", Map.of("conversationId", id, "content", content));
            Message result = readMessage(scope, id, sent, new HashSet<>());
            apply(scope, () -> {
                merge(id, List.of(result));
                Conversation conversation = byId.get(id);
                if (conversation != null && !encrypted) conversation.updatePreview(result.getContent(), result.getSentAt());
                sortConversations();
                updateUnread();
            });
            // Only polling advances the receive cursor, so an incoming message
            // committed just before this send cannot be skipped.
            return ValidationResult.success(result);
        } catch (java.security.GeneralSecurityException | IOException | RuntimeException e) { return failure(e); }
    }

    @Override public List<Message> searchMessages(long id, String query) {
        try {
            Scope scope = scope();
            String needle = query == null ? "" : query.strip().toLowerCase(java.util.Locale.ROOT);
            if (!requireConversation(scope, id).isEncrypted() && !needle.isEmpty()) {
                var found = mapMessages(scope, id, request(scope, "MESSAGE_SEARCH",
                        Map.of("conversationId", id, "query", query, "limit", 200)));
                if (found.size() < 200) return found;
            }
            return reloadHistory(scope, id).stream().filter(Message::isReadable)
                    .filter(m -> m.getContent().toLowerCase(java.util.Locale.ROOT).contains(needle)).toList();
        } catch (RemoteException denied) {
            if ("FORBIDDEN".equals(denied.getCode())) return List.of();
            throw new IllegalStateException(denied.getMessage(), denied);
        } catch (IOException e) { throw new IllegalStateException(e.getMessage(), e); }
    }

    @Override public ValidationResult<Void> hideMessage(long messageId) {
        try {
            Scope scope = scope();
            request(scope, "MESSAGE_HIDE", Map.of("messageId", messageId));
            apply(scope, () -> {
                for (var entry : messages.entrySet()) {
                    if (entry.getValue().stream().anyMatch(message -> message.getId() == messageId)) {
                        hidden.computeIfAbsent(entry.getKey(), key -> new HashSet<>()).add(messageId);
                        entry.getValue().removeIf(message -> message.getId() == messageId);
                    }
                }
                updateUnread();
            });
            refreshConversations(scope);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    @Override public ValidationResult<Void> hideMessages(long id, List<Long> ids) {
        try {
            Scope scope = scope();
            Set<Long> selected = Set.copyOf(ids);
            request(scope, "MESSAGE_HIDE_MANY", Map.of("conversationId", id, "messageIds", selected.stream().toList()));
            apply(scope, () -> {
                hidden.computeIfAbsent(id, ignored -> new HashSet<>()).addAll(selected);
                messageList(id).removeIf(message -> selected.contains(message.getId()));
                updateUnread();
            });
            refreshConversations(scope);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    @Override public ValidationResult<Void> clearHistory(long id) {
        try {
            Scope scope = scope();
            long through = RemoteData.number(request(scope, "MESSAGE_CLEAR", Map.of("conversationId", id)), "clearedThroughSequence");
            apply(scope, () -> {
                cleared.merge(id, through, Math::max);
                messageList(id).removeIf(message -> message.getSequence() <= through);
                cursors.merge(id, through, Math::max);
                readThrough.merge(id, through, Math::max);
                updateUnread();
            });
            refreshConversations(scope);
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    @Override public ValidationResult<Void> loadOlderMessages(long id) {
        try {
            Scope scope = scope();
            AtomicReference<Long> first = new AtomicReference<>();
            apply(scope, () -> { if (!getMessages(id).isEmpty()) first.set(getMessages(id).get(0).getSequence()); });
            Long before = first.get();
            Map<String, Object> payload = new HashMap<>();
            payload.put("conversationId", id);
            payload.put("limit", 200);
            if (before != null) payload.put("beforeSequence", before);
            List<Message> older = mapMessages(scope, id, request(scope, "MESSAGES", payload));
            apply(scope, () -> merge(id, older));
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    // Reconcile on open and search, including older messages hidden on another device.
    private List<Message> reloadHistory(Scope scope, long id) throws IOException {
        Set<Long> previouslyLoaded = new HashSet<>();
        apply(scope, () -> getMessages(id).forEach(m -> previouslyLoaded.add(m.getId())));
        Map<String, Object> payload = new HashMap<>(Map.of("conversationId", id, "limit", 200));
        List<Message> all = new ArrayList<>();
        long before = Long.MAX_VALUE;
        while (true) {
            var page = request(scope, "MESSAGES", payload);
            List<Message> batch = mapMessages(scope, id, page);
            all.addAll(batch);
            if (!Boolean.TRUE.equals(page.get("more"))) break;
            if (batch.isEmpty() || batch.get(0).getSequence() >= before) throw new IOException("Invalid history cursor");
            before = batch.get(0).getSequence();
            payload.put("beforeSequence", before);
        }
        all.sort(Comparator.comparingLong(Message::getSequence));
        all.forEach(m -> previouslyLoaded.remove(m.getId()));
        AtomicReference<List<Message>> visible = new AtomicReference<>(List.of());
        apply(scope, () -> {
            if (!byId.containsKey(id)) return;
            hidden.computeIfAbsent(id, ignored -> new HashSet<>()).addAll(previouslyLoaded);
            messageList(id).removeIf(m -> previouslyLoaded.contains(m.getId()));
            merge(id, all);
            if (!all.isEmpty()) cursors.merge(id, all.get(all.size() - 1).getSequence(), Math::max);
            updateUnread();
            visible.set(List.copyOf(getMessages(id)));
        });
        return visible.get();
    }

    private Message readMessage(Scope scope, long id, Map<?, ?> data, Set<Integer> unavailableVersions) throws IOException {
        Message message = RemoteData.message(data);
        if (id != message.getConversationId()) throw new IOException("Unexpected conversation");
        if (message.getPayload() != null) return devices().decrypt(this, scope, message, unavailableVersions);
        Conversation conversation = byId.get(id);
        if (conversation != null && conversation.isEncrypted() && message.isReadable()) {
            return new Message(message.getId(), id, message.getSenderId(), message.getSequence(),
                    "Unable to decrypt this message", message.getSentAt(), null, false);
        }
        return message;
    }

    private List<Message> mapMessages(Scope scope, long id, Map<?, ?> data) throws IOException {
        List<Message> result = new ArrayList<>();
        Set<Integer> unavailableVersions = new HashSet<>();
        for (Object value : list(data, "messages")) result.add(readMessage(scope, id, object(value), unavailableVersions));
        result.sort(Comparator.comparingLong(Message::getSequence));
        return result;
    }

    private void merge(long id, List<Message> next) {
        ObservableList<Message> target = messageList(id);
        Map<Long, Message> unique = new HashMap<>();
        for (Message message : target) unique.put(message.getId(), message);
        for (Message message : next) {
            if (message.getConversationId() != id) throw new IllegalArgumentException("Message belongs to another conversation");
            if (message.getSequence() > cleared.getOrDefault(id, 0L)
                    && !hidden.getOrDefault(id, Set.of()).contains(message.getId())) unique.merge(message.getId(), message,
                            (old, incoming) -> !old.isReadable() && incoming.isReadable() ? incoming : old);
        }
        List<Message> merged = unique.values().stream().sorted(Comparator.comparingLong(Message::getSequence)).toList();
        for (int i = 0; i < target.size(); i++) {
            Message updated = unique.get(target.get(i).getId());
            if (updated != target.get(i)) target.set(i, updated);
        }
        boolean prefix = target.size() <= merged.size();
        for (int index = 0; prefix && index < target.size(); index++) prefix = target.get(index).getId() == merged.get(index).getId();
        if (prefix) {
            target.addAll(merged.subList(target.size(), merged.size()));
            return;
        }
        // Insert in place to preserve selection and scroll position while polling.
        for (int index = 0; index < merged.size(); index++) {
            if (index >= target.size() || target.get(index).getId() != merged.get(index).getId()) target.add(index, merged.get(index));
        }
    }

    private void updateUnread() {
        for (var entry : messages.entrySet()) {
            long read = readThrough.getOrDefault(entry.getKey(), 0L);
            unread.put(entry.getKey(), (int) entry.getValue().stream()
                    .filter(message -> message.getSequence() > read && message.getSenderId() != currentUserId.getAsLong()).count());
        }
        unreadCount.set(unread.values().stream().mapToInt(Integer::intValue).sum());
    }

    private void sortConversations() {
        var order = Comparator.comparing(Conversation::getLastMessageAt).reversed().thenComparingLong(Conversation::getId);
        if (!conversations.equals(conversations.stream().sorted(order).toList())) {
            FXCollections.sort(conversations, order);
        }
    }

    public void clear() {
        reset(() -> {
            clearSelection();
            messages.values().forEach(List::clear);
            conversations.clear(); byId.clear(); peers.clear(); messages.clear(); messageViews.clear();
            cursors.clear(); readThrough.clear(); unread.clear(); hidden.clear(); cleared.clear(); unreadCount.set(0);
        });
    }
}
