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
import com.chatsystem.shared.model.status.UserStatus;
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
    private final RemoteEntityService entities;
    private final LongSupplier currentUserId;
    private final ObservableList<Conversation> conversations = FXCollections.observableArrayList(conversation ->
            new Observable[]{conversation.nameProperty(), conversation.lastMessageAtProperty(), conversation.lastMessagePreviewProperty(),
                    conversation.assignedResponderIdProperty(), conversation.assignmentStatusProperty()});
    private final ObservableList<Conversation> conversationView = FXCollections.unmodifiableObservableList(conversations);
    private final Map<Long, Conversation> byId = new ConcurrentHashMap<>();
    private final Map<Long, UserAccount> peers = new ConcurrentHashMap<>();
    private final Map<Long, UserAccount> requesters = new ConcurrentHashMap<>();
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
        this(client, token, social, publish, currentUserId, devices, null);
    }

    public RemoteChatService(ApiClient client, Supplier<String> token, SocialService social, Consumer<Runnable> publish,
                             LongSupplier currentUserId, RemoteDevices devices, RemoteEntityService entities) {
        super(client, token, publish);
        this.devices = devices;
        this.entities = entities;
        this.social = social;
        this.currentUserId = currentUserId;
        if (entities != null) {
            entities.scope().entityIdProperty().addListener((obs, before, after) -> {
                // Reject old in-flight responses and clear messages before the inbox changes.
                clear();
            });
            entities.onConversationChanged(this::entityChanged);
        }
    }

    private long actingEntityId() { return entities == null ? 0 : entities.actingEntityId(); }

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
        Scope scope = sessionScope();
        List<Long> ids = refreshConversations(scope);
        for (long id : ids) {
            try { fetchNew(scope, id); }
            catch (RemoteException denied) {
                if (!"FORBIDDEN".equals(denied.getCode())) throw denied;
                forgetConversation(scope, id);
            }
        }
    }

    public void refreshConversations() throws IOException { refreshConversations(sessionScope()); }

    private List<Long> refreshConversations(Scope scope) throws IOException {
        long revision = metadataRevision.incrementAndGet();
        long acting = actingEntityId();
        List<Map<?, ?>> data = new ArrayList<>();
        if (acting == 0) {
            for (Object value : list(request(scope, "CONVERSATIONS", Map.of()), "conversations")) {
                data.add(object(value));
            }
        }
        if (entities != null) data.addAll(entities.conversations(scope.token(), acting));
        for (Map<?, ?> item : data) RemoteData.conversation(item);
        apply(scope, () -> {
            if (revision != metadataRevision.get() || actingEntityId() != acting) return;
            Set<Long> retained = new HashSet<>();
            for (Map<?, ?> item : data) retained.add(rememberConversation(item).getId());
            conversations.removeIf(conversation -> !retained.contains(conversation.getId()));
            byId.keySet().removeIf(id -> !retained.contains(id));
            peers.keySet().retainAll(retained);
            requesters.keySet().retainAll(retained);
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
        return current(scope) && revision == metadataRevision.get()
                ? data.stream().map(item -> RemoteData.number(item, "id")).toList() : List.of();
    }

    // Invoked on the publishing thread, including after GROUP_CREATE.
    Conversation rememberConversation(Map<?, ?> data) {
        Conversation incoming = RemoteData.conversation(data);
        Conversation conversation = byId.putIfAbsent(incoming.getId(), incoming);
        boolean added = conversation == null;
        if (conversation == null) {
            conversation = incoming;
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
        if (incoming.getEntityId() != 0) {
            if (actingEntityId() != 0) {
                String name = Objects.toString(data.get("requesterDisplayName"), "Account #" + incoming.getRequesterId());
                var requester = requesters.computeIfAbsent(incoming.getId(), ignored -> new UserAccount(
                        incoming.getRequesterId(), "", name, "", "", UserStatus.ACTIVE, incoming.getCreatedAt()));
                requester.updateProfile(name, "", "");
            }
            if (conversation.getAssignedResponderId() != incoming.getAssignedResponderId()
                    || !Objects.equals(conversation.getAssignmentStatus(), incoming.getAssignmentStatus())
                    || conversation.getQueueOrder() != incoming.getQueueOrder()) {
                conversation.updateAssignment(incoming.getAssignedResponderId(), incoming.getAssignmentStatus(), incoming.getQueueOrder());
            }
            if (data.get("readThroughSequence") instanceof Number read) {
                readThrough.merge(conversation.getId(), read.longValue(), Math::max);
            }
        }
        if (added) conversations.add(conversation);
        return conversation;
    }

    private void entityChanged(Map<?, ?> data) {
        metadataRevision.incrementAndGet();
        Conversation changed = RemoteData.conversation(data);
        if (!entities.canAccess(changed)) {
            removeConversation(changed.getId());
            return;
        }
        Conversation existing = byId.get(changed.getId());
        if (existing == null) rememberConversation(data);
        else existing.updateAssignment(changed.getAssignedResponderId(), changed.getAssignmentStatus(), changed.getQueueOrder());
        sortConversations();
    }

    private Map<String, Object> chatRequest(Scope scope, long id, String operation, Map<String, Object> fields)
            throws IOException {
        Conversation thread = requireConversation(scope, id);
        boolean entity = thread.getEntityId() != 0;
        Map<String, Object> payload = new HashMap<>(fields);
        payload.put(entity ? "threadId" : "conversationId", id);
        if (entity) payload.putAll(RemoteEntityService.scoped(actingEntityId()));
        String type = entity ? "ENTITY_" + operation : switch (operation) {
            case "MESSAGES" -> "MESSAGES";
            case "HIDE" -> "MESSAGE_HIDE_MANY";
            default -> "MESSAGE_" + operation;
        };
        return request(scope, type, payload);
    }

    private void markEntityRead(Scope scope, long id, long through) throws IOException {
        Conversation thread = byId.get(id);
        if (thread != null && thread.getEntityId() != 0 && through > readThrough.getOrDefault(id, 0L)) {
            chatRequest(scope, id, "READ", Map.of("throughSequence", through));
        }
    }

    private void fetchNew(Scope scope, long conversationId) throws IOException {
        long after = cursors.getOrDefault(conversationId, 0L);
        boolean more;
        do {
            if (!current(scope) || !byId.containsKey(conversationId)) return;
            Map<String, Object> page = chatRequest(scope, conversationId, "MESSAGES",
                    Map.of("afterSequence", after, "limit", 200));
            List<Message> next = mapMessages(scope, conversationId, page);
            more = Boolean.TRUE.equals(page.get("more"));
            long last = next.stream().mapToLong(Message::getSequence).max().orElse(after);
            if (more && last <= after) throw new IOException("Backend trả cursor không tiến lên.");
            long cursor = last;
            if (selectedId == conversationId) markEntityRead(scope, conversationId, cursor);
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
    @Override public Optional<UserAccount> entityRequester(long id) { return Optional.ofNullable(requesters.get(id)); }
    @Override public boolean isUnread(long id) { return unread.getOrDefault(id, 0) > 0; }

    @Override public ValidationResult<Void> selectConversation(long id) {
        long revision = selectionRevision.incrementAndGet();
        try {
            Scope scope = sessionScope();
            if (!byId.containsKey(id)) refreshConversations(scope);
            if (!byId.containsKey(id)) throw new IOException("Hội thoại không còn khả dụng.");
            try {
                var history = reloadHistory(scope, id);
                if (selectionRevision.get() == revision && !history.isEmpty()) {
                    markEntityRead(scope, id, history.get(history.size() - 1).getSequence());
                }
            } catch (RemoteException denied) {
                if ("FORBIDDEN".equals(denied.getCode())) forgetConversation(scope, id);
                throw denied;
            }
            apply(scope, () -> {
                if (selectionRevision.get() != revision) return;
                selectedId = id;
                selected.set(byId.get(id));
                readThrough.merge(id, cursors.getOrDefault(id, 0L), Math::max);
                updateUnread();
            });
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    private void forgetConversation(Scope scope, long id) {
        apply(scope, () -> removeConversation(id));
    }

    private void removeConversation(long id) {
        Conversation conversation = byId.remove(id);
        if (conversation != null) conversations.remove(conversation);
        peers.remove(id);
        requesters.remove(id);
        ObservableList<Message> history = messages.get(id);
        if (history != null) history.clear();
        cursors.remove(id);
        readThrough.remove(id);
        unread.remove(id);
        if (selectedId == id) clearSelection();
        updateUnread();
    }

    @Override public void clearSelection() {
        selectionRevision.incrementAndGet();
        selectedId = 0;
        selected.set(null);
    }

    @Override public ValidationResult<Conversation> startConversation(long recipientId) {
        try {
            Scope scope = sessionScope();
            if (actingEntityId() != 0) throw new RemoteException("FORBIDDEN", "Switch to your personal identity first.");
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
            Scope scope = sessionScope();
            Conversation thread = requireConversation(scope, id);
            boolean encrypted = thread.isEncrypted();
            Map<String, Object> sent = encrypted
                    ? request(scope, "MESSAGE_SEND_ENCRYPTED", devices().encrypt(this, scope, id, content))
                    : chatRequest(scope, id, "SEND", Map.of("content", content));
            Message result = readMessage(scope, id, sent, new HashSet<>());
            apply(scope, () -> {
                if (!byId.containsKey(id)) return;
                merge(id, List.of(result));
                Conversation conversation = byId.get(id);
                if (conversation != null && !encrypted) conversation.updatePreview(result.getContent(), result.getSentAt());
                sortConversations();
                updateUnread();
            });
            if (thread.getEntityId() != 0 && !"ASSIGNED".equals(thread.getAssignmentStatus())) {
                try { refreshConversations(scope); }
                catch (IOException | RuntimeException ignored) { /* The send succeeded. Polling retries the refresh. */ }
            }
            // Only polling advances the receive cursor, so an incoming message
            // committed just before this send cannot be skipped.
            return ValidationResult.success(result);
        } catch (java.security.GeneralSecurityException | IOException | RuntimeException e) { return failure(e); }
    }

    @Override public List<Message> searchMessages(long id, String query) {
        try {
            Scope scope = sessionScope();
            String needle = query == null ? "" : query.strip().toLowerCase(java.util.Locale.ROOT);
            if (!requireConversation(scope, id).isEncrypted() && !needle.isEmpty()) {
                var found = mapMessages(scope, id, chatRequest(scope, id, "SEARCH",
                        Map.of("query", query, "limit", 200)));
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
            Scope scope = sessionScope();
            var owner = new AtomicReference<Conversation>();
            apply(scope, () -> messages.forEach((id, history) -> {
                if (history.stream().anyMatch(message -> message.getId() == messageId)) owner.set(byId.get(id));
            }));
            if (owner.get() != null && owner.get().getEntityId() != 0) {
                return hideMessages(owner.get().getId(), List.of(messageId));
            }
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
            Scope scope = sessionScope();
            Set<Long> selected = Set.copyOf(ids);
            chatRequest(scope, id, "HIDE", Map.of("messageIds", selected.stream().toList()));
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
            Scope scope = sessionScope();
            long through = RemoteData.number(chatRequest(scope, id, "CLEAR", Map.of()), "clearedThroughSequence");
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
            Scope scope = sessionScope();
            AtomicReference<Long> first = new AtomicReference<>();
            apply(scope, () -> { if (!getMessages(id).isEmpty()) first.set(getMessages(id).get(0).getSequence()); });
            Long before = first.get();
            Map<String, Object> payload = new HashMap<>();
            payload.put("limit", 200);
            if (before != null) payload.put("beforeSequence", before);
            List<Message> older = mapMessages(scope, id, chatRequest(scope, id, "MESSAGES", payload));
            apply(scope, () -> merge(id, older));
            return ValidationResult.success(null);
        } catch (IOException | RuntimeException e) { return failure(e); }
    }

    // Reconcile on open and search, including older messages hidden on another device.
    private List<Message> reloadHistory(Scope scope, long id) throws IOException {
        Set<Long> previouslyLoaded = new HashSet<>();
        apply(scope, () -> getMessages(id).forEach(m -> previouslyLoaded.add(m.getId())));
        Map<String, Object> payload = new HashMap<>(Map.of("limit", 200));
        List<Message> all = new ArrayList<>();
        long before = Long.MAX_VALUE;
        while (true) {
            var page = chatRequest(scope, id, "MESSAGES", payload);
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
            conversations.clear(); byId.clear(); peers.clear(); requesters.clear(); messages.clear(); messageViews.clear();
            cursors.clear(); readThrough.clear(); unread.clear(); hidden.clear(); cleared.clear(); unreadCount.set(0);
        });
    }
}
