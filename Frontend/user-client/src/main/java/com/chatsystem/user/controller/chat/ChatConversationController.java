package com.chatsystem.user.controller.chat;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.service.ChatService;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.service.SocialService;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.user.navigation.*;
import com.chatsystem.user.ui.DisabledControlSupport;
import com.chatsystem.user.ui.cell.MessageBubble;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.HBox;

import java.util.Objects;

public abstract class ChatConversationController {
    protected final ChatService chat;
    protected final UserNavigator navigator;
    private final UserSession session;
    private final java.util.function.LongFunction<java.util.Optional<UserAccount>> directory;
    private long conversationId;
    private String entityAvatarKey;
    @FXML private Button transferButton, resolveButton;
    @FXML private StackPane entityAvatar;
    private final javafx.beans.InvalidationListener entityUpdates = ignored -> refreshEntityHeader();
    private void refreshEntityHeader() {
        if (messageField == null) return;
        var service = navigator.entities();
        Conversation conversation = chat.getConversations().stream().filter(c -> c.getId() == conversationId).findFirst().orElse(null);
        boolean entity = conversation != null && conversation.getEntityId() != 0;
        if (transferButton != null) {
            boolean manage = entity && service.canManage(conversation);
            transferButton.setVisible(manage); transferButton.setManaged(manage);
            resolveButton.setVisible(manage); resolveButton.setManaged(manage);
            entityAvatar.setVisible(entity); entityAvatar.setManaged(entity);
            var profile = entity ? service.find(conversation.getEntityId()) : null;
            var account = profile == null ? null : profile.getAccount();
            String avatarKey = account == null ? null : account.getId() + "\n" + account.getDisplayName() + "\n" + account.getAvatar();
            if (!Objects.equals(avatarKey, entityAvatarKey)) {
                entityAvatarKey = avatarKey;
                entityAvatar.getChildren().clear();
                if (account != null) entityAvatar.getChildren().add(com.chatsystem.shared.ui.AccountAvatar.create(account));
            }
        }
        boolean canReply = entity && service.canReply(conversation);
        if (entity) {
            String guidance = "";
            if (!canReply) {
                guidance = " · Read-only";
            } else if ("RESOLVED".equals(conversation.getAssignmentStatus())) {
                guidance = " · Send a message to reopen";
            }
            presenceLabel.textProperty().unbind();
            presenceLabel.setText((service.isEntityAvailable(conversation.getEntityId()) ? "Available" : "No responders available")
                    + " · " + conversation.getAssignmentStatus() + " · Assigned: " + service.userName(conversation.getAssignedResponderId())
                    + guidance);
        }
        boolean revoked = conversationId != 0 && service.isAvailable() && conversation == null;
        messageField.setDisable(revoked || entity && !canReply);
        if (revoked) { messageField.clear(); if (presenceLabel != null) { presenceLabel.textProperty().unbind(); presenceLabel.setText("Conversation is no longer available in this identity"); } }
    }
    @FXML private void transfer() {
        var conversation = chat.getSelectedConversation(); if (conversation == null) return;
        EntityDialogs.transfer(navigator.entities(), conversation, session.getCurrentUser().getId(),
                messageField.getScene().getWindow(), navigator.stylesheet(), feedbackLabel);
    }
    @FXML private void resolve() {
        var service = navigator.entities();
        long id = conversationId;
        com.chatsystem.user.ui.ServiceTasks.run(service, feedbackLabel, "Resolving…", () -> service.resolve(id),
                result -> feedback(result.isSuccess() ? "Conversation resolved" : result.errors().get(0).message()));
    }
    @FXML private Label conversationTitle, presenceLabel;
    @FXML private ListView<Message> messageList;
    @FXML private ListView<Conversation> conversationList;
    @FXML private TextField messageField;
    @FXML private Button sendButton;
    @FXML protected Label feedbackLabel;
    @FXML private TextField conversationSearchField;
    private javafx.collections.transformation.FilteredList<Conversation> filteredConversations;
    private String conversationFilter = "ALL";
    private long pendingFocus;
    private boolean historyReady;
    @FXML private Button assistantButton;
    private boolean followLatest = true;
    private javafx.collections.ListChangeListener<Message> messageChanges;
    private javafx.collections.WeakListChangeListener<Message> weakMessageChanges;
    private final javafx.beans.value.ChangeListener<Number> unreadChanges = (o, a, b) -> {
        refreshConversationFilter(); if (conversationList != null) conversationList.refresh();
    };
    @FXML private Button attachmentButton;
    @FXML private StackPane attachmentWrapper;
    @FXML private Button detailsButton;
    @FXML private StackPane detailsWrapper;
    @FXML private HBox confirmationBar;
    @FXML private Label confirmationLabel;
    private Runnable pendingAction;

    ChatConversationController(ChatService chat, UserSession session, AdminService directory, UserNavigator navigator) {
        this.chat = Objects.requireNonNull(chat); this.session=Objects.requireNonNull(session);
        this.directory=Objects.requireNonNull(directory)::getUser; this.navigator = Objects.requireNonNull(navigator);
    }

    ChatConversationController(ChatService chat, UserSession session, SocialService directory, UserNavigator navigator) {
        this.chat = Objects.requireNonNull(chat); this.session = Objects.requireNonNull(session);
        this.directory = id -> session.getCurrentUser() != null && session.getCurrentUser().getId() == id
                ? java.util.Optional.of(session.getCurrentUser()) : directory.findUser(id);
        this.navigator = Objects.requireNonNull(navigator);
    }

    @FXML private void initialize() {
        sendButton.disableProperty().bind(messageField.disableProperty());
        messageList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        messageList.setCellFactory(ignored -> new MessageBubble(session.getCurrentUser().getId(), this::displayName, this::requestHide,
                message -> assistant(), id -> directory.apply(id).orElse(null), this::reportMessage,
                id -> navigator.entities().find(id) == null ? "Organization" : navigator.entities().find(id).getAccount().getDisplayName()));
        messageList.setPlaceholder(new Label("No messages yet"));
        messageList.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, event -> {
            var bar = messageList.lookupAll(".scroll-bar").stream().filter(javafx.scene.control.ScrollBar.class::isInstance)
                    .map(javafx.scene.control.ScrollBar.class::cast).filter(value -> value.getOrientation() == javafx.geometry.Orientation.VERTICAL).findFirst();
            followLatest = event.getDeltaY() < 0 && bar.map(value -> value.getValue() >= value.getMax() - 0.05).orElse(true);
        });
        if (navigator.entities().isAvailable()) {
            attachmentButton.setDisable(false); attachmentButton.setTooltip(new Tooltip("Quick Connect to an organization (personal identity)"));
            attachmentButton.setOnAction(event -> {
                if (navigator.entities().scope().getEntityId() != 0) feedback("Switch to personal identity to use Quick Connect");
                else navigator.quickConnect();
            });
            navigator.entities().revisionProperty().addListener(new javafx.beans.WeakInvalidationListener(entityUpdates));
            chat.getConversations().addListener(new javafx.beans.WeakInvalidationListener(entityUpdates));
        } else DisabledControlSupport.install(attachmentButton, attachmentWrapper,
                "Attachments are unavailable in the frontend-only demo.");
        if (detailsButton != null) DisabledControlSupport.install(detailsButton, detailsWrapper,
                "Private contact details are unavailable because no contact details screen is supplied.");
        messageField.setOnAction(event -> send());
        if (conversationList != null) {
            filteredConversations = new javafx.collections.transformation.FilteredList<>(chat.getConversations());
            conversationList.setItems(filteredConversations);
            if (conversationSearchField != null) conversationSearchField.textProperty().addListener((o, a, b) -> refreshConversationFilter());
            chat.unreadCountProperty().addListener(new javafx.beans.value.WeakChangeListener<>(unreadChanges));
            conversationList.setCellFactory(ignored -> new com.chatsystem.user.ui.cell.ConversationCell(chat));
            conversationList.setOnMouseClicked(event -> { if (event.getClickCount() == 2) openConversation(); });
        }
    }

    private String displayName(long userId) {
        return directory.apply(userId).map(UserAccount::getDisplayName)
                .or(() -> chat.entityRequester(conversationId).filter(user -> user.getId() == userId).map(UserAccount::getDisplayName))
                .orElseGet(() -> navigator.entities().isAvailable() ? navigator.entities().userName(userId) : "Account #" + userId);
    }

    public void present(long id) {
        conversationId = id;
        historyReady = false;
        assistantButton.setDisable(true);
        if (weakMessageChanges != null) messageList.getItems().removeListener(weakMessageChanges);
        messageList.setItems(chat.getMessages(id));
        messageChanges = change -> {
            boolean added = false;
            while (change.next()) added |= change.wasAdded();
            if (historyReady && added && followLatest && pendingFocus == 0) javafx.application.Platform.runLater(() -> {
                if (followLatest) messageList.scrollTo(messageList.getItems().size() - 1);
            });
        };
        weakMessageChanges = new javafx.collections.WeakListChangeListener<>(messageChanges);
        messageList.getItems().addListener(weakMessageChanges);
        com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Loading messages…", () -> chat.selectConversation(id), result -> {
            if (!result.isSuccess()) { feedback(result.errors().get(0).message()); return; }
            Conversation conversation = chat.getSelectedConversation();
            if (conversation == null || conversation.getId() != conversationId) return;
            historyReady = true;
            refreshEntityHeader();
            assistantButton.setDisable(false);
            conversationTitle.textProperty().unbind();
            conversationTitle.textProperty().bind(chat.directPeer(id).map(UserAccount::displayNameProperty).orElse(conversation.nameProperty()));
            if (conversationList != null) conversationList.getSelectionModel().select(conversation);
            messageList.refresh();
            feedback("");
            if (pendingFocus != 0) tryFocus();
            else messageList.scrollTo(messageList.getItems().size() - 1);
        });
        if (presenceLabel != null) {
            presenceLabel.textProperty().unbind();
            presenceLabel.setText("Presence unavailable");
            chat.directPeer(id).ifPresent(peer -> presenceLabel.textProperty().bind(
                    javafx.beans.binding.Bindings.when(peer.onlineProperty()).then("Online").otherwise("Offline")));
        }
        refreshEntityHeader();
    }

    public void focusMessage(long messageId) {
        pendingFocus = messageId;
        followLatest = false;
        if (historyReady) tryFocus();
    }

    private void tryFocus() {
        var target = messageList.getItems().stream().filter(m -> m.getId() == pendingFocus).findFirst();
        pendingFocus = 0;
        if (target.isEmpty()) {
            feedback("This message is hidden or no longer available to your account.");
            return;
        }
        Message message = target.get();
        messageList.getSelectionModel().clearSelection();
        messageList.getSelectionModel().select(message);
        messageList.scrollTo(message);
        followLatest = false;
    }

    private void openConversation() {
        Conversation selected=conversationList.getSelectionModel().getSelectedItem(); if(selected==null)return;
        navigator.navigate(ViewRequest.conversation(selected.getType()==com.chatsystem.shared.model.status.ConversationType.GROUP?UserRoute.CHAT_GROUP:UserRoute.CHAT_PRIVATE,selected.getId()));
    }

    @FXML private void send() {
        String content = messageField.getText();
        com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Sending…", () -> chat.sendMessage(conversationId, content), result -> {
            if (!result.isSuccess()) {
                feedback("Send not confirmed: " + result.errors().get(0).message() + " Check the conversation before sending again.");
                return;
            }
            if (Objects.equals(messageField.getText(), content)) messageField.clear();
            feedback(""); followLatest = true; messageList.scrollTo(result.value().orElseThrow());
        });
    }

    @FXML private void hideSelectedMessages() {
        var selection = messageList.getSelectionModel().getSelectedItems();
        var ids = selection.stream().map(Message::getId).toList();
        if (ids.isEmpty()) { feedback("Choose messages to hide"); return; }
        if (ids.size() == 1) { requestHide(selection.get(0)); return; }
        confirm("Hide " + ids.size() + " messages for your account?", () ->
                com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Hiding messages…",
                        () -> chat.hideMessages(conversationId, ids), result ->
                                feedback(result.isSuccess() ? "Messages hidden for you" : result.errors().get(0).message())));
    }
    private void requestHide(Message message) {
        confirm("Hide this message for your account?", () -> com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Hiding message…",
                () -> chat.hideMessage(message.getId()), result -> feedback(result.isSuccess() ? "Message hidden for you" : result.errors().get(0).message())));
    }

    @FXML private void clearHistory() {
        confirm("Clear visible history for your account?", () -> com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Clearing history…",
                () -> chat.clearHistory(conversationId), result -> feedback(result.isSuccess() ? "Conversation history cleared for you" : result.errors().get(0).message())));
    }

    @FXML private void loadOlder() {
        followLatest = false;
        com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Loading older messages…",
                () -> chat.loadOlderMessages(conversationId), result -> feedback(result.isSuccess() ? "" : result.errors().get(0).message()));
    }

    @FXML private void filterAll() { conversationFilter = "ALL"; refreshConversationFilter(); }
    @FXML private void filterUnread() { conversationFilter = "UNREAD"; refreshConversationFilter(); }
    @FXML private void filterGroups() { conversationFilter = "GROUPS"; refreshConversationFilter(); }
    private void refreshConversationFilter() {
        if (filteredConversations == null) return;
        String query = conversationSearchField == null ? "" : conversationSearchField.getText().strip().toLowerCase(java.util.Locale.ROOT);
        filteredConversations.setPredicate(conversation -> (query.isEmpty() || chat.titleOf(conversation).toLowerCase(java.util.Locale.ROOT).contains(query)
                || conversation.getLastMessagePreview().toLowerCase(java.util.Locale.ROOT).contains(query))
                && (!"UNREAD".equals(conversationFilter) || chat.isUnread(conversation.getId()))
                && (!"GROUPS".equals(conversationFilter) || conversation.getType() == com.chatsystem.shared.model.status.ConversationType.GROUP));
    }

    @FXML private void reload() { present(conversationId); }

    @FXML private void search() { navigator.navigate(ViewRequest.conversation(UserRoute.MESSAGE_SEARCH, conversationId)); }
    @FXML private void assistant() {
        long id = conversationId;
        long userId = session.getCurrentUser().getId();
        navigator.showAssistant(id, messageField.getText(), text -> {
            if (messageField.getScene() == null || conversationId != id || session.getCurrentUser() == null
                    || session.getCurrentUser().getId() != userId
                    || chat.getConversations().stream().noneMatch(conversation -> conversation.getId() == id)) return;
            messageField.setText(text);
            messageField.requestFocus();
        });
    }

    @FXML private void reportSelected() {
        Message message = messageList.getSelectionModel().getSelectedItem();
        if (message == null) { feedback("Choose a message to report"); return; }
        reportMessage(message);
    }

    private void reportMessage(Message message) {
        if (navigator.entities() instanceof com.chatsystem.shared.remote.RemoteEntityService
                && chat.getConversations().stream().anyMatch(conversation ->
                        conversation.getId() == message.getConversationId() && conversation.getEntityId() != 0)) {
            feedback("Spam reporting is unavailable for organizational conversations.");
            return;
        }
        if (message.getSenderId() == session.getCurrentUser().getId()) { feedback("Choose another user's message"); return; }
        navigator.showDialog("/fxml/dialogs/new-report.fxml", "Report spam", controller ->
                ((com.chatsystem.user.controller.report.NewReportDialogController) controller).present(message));
    }
    @FXML private void confirmAction(){if(pendingAction!=null)pendingAction.run();cancelAction();}
    @FXML private void cancelAction(){pendingAction=null;confirmationBar.setVisible(false);confirmationBar.setManaged(false);}
    private void confirm(String text,Runnable action){pendingAction=action;confirmationLabel.setText(text);confirmationBar.setManaged(true);confirmationBar.setVisible(true);}
    @FXML private void back() { navigator.navigate(ViewRequest.of(UserRoute.CHAT_HOME)); }
    @FXML private void newConversation() { navigator.showDialog("/fxml/dialogs/new-conversation.fxml", "New conversation"); }
    protected long conversationId() { return conversationId; }
    protected void feedback(String text) { feedbackLabel.setText(text); }
}
