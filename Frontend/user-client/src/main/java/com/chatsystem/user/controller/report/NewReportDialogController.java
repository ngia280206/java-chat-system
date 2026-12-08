package com.chatsystem.user.controller.report;

import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.service.ChatService;
import com.chatsystem.shared.service.ReportService;
import com.chatsystem.shared.service.SocialService;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class NewReportDialogController {
    private static final DateTimeFormatter MESSAGE_TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm")
            .withZone(ZoneId.systemDefault());

    private final ReportService reports;
    private final ChatService chat;
    private final SocialService social;
    private final UserSession session;
    private final Map<Long, ObservableList<Message>> messageLists = new HashMap<>();
    private final InvalidationListener conversationsChanged = ignored -> observeMessages();
    private final InvalidationListener messagesChanged = ignored -> updateChoices();
    private final WeakInvalidationListener messageListener = new WeakInvalidationListener(messagesChanged);
    private boolean messagePinned;

    @FXML private ComboBox<Message> messageChoice;
    @FXML private TextArea reasonField;
    @FXML private Label feedbackLabel, emptyMessageLabel;
    @FXML private Button submitReportButton;

    public NewReportDialogController(ReportService reports, ChatService chat, SocialService social, UserSession session) {
        this.reports = reports;
        this.chat = chat;
        this.social = social;
        this.session = session;
    }

    @FXML
    private void initialize() {
        messageChoice.setConverter(new StringConverter<>() {
            @Override public String toString(Message message) {
                return message == null ? "" : describe(message);
            }

            @Override public Message fromString(String text) {
                return null;
            }
        });
        emptyMessageLabel.managedProperty().bind(emptyMessageLabel.visibleProperty());
        chat.getConversations().addListener(new WeakInvalidationListener(conversationsChanged));
        observeMessages();
    }

    private void observeMessages() {
        Set<Long> activeConversations = new HashSet<>();
        for (var conversation : chat.getConversations()) {
            long id = conversation.getId();
            activeConversations.add(id);
            messageLists.computeIfAbsent(id, key -> {
                var messages = chat.getMessages(key);
                messages.addListener(messageListener);
                return messages;
            });
        }
        messageLists.entrySet().removeIf(entry -> {
            if (activeConversations.contains(entry.getKey())) return false;
            entry.getValue().removeListener(messageListener);
            return true;
        });
        updateChoices();
    }

    private void updateChoices() {
        var account = session.getCurrentUser();
        var choices = messageLists.values().stream().flatMap(ObservableList::stream)
                .filter(message -> account != null && message.getSenderId() != account.getId())
                .sorted(Comparator.comparing(Message::getSentAt).thenComparingLong(Message::getId).reversed())
                .toList();
        Message previous = messageChoice.getValue();
        if (!messageChoice.getItems().equals(choices)) {
            messageChoice.getItems().setAll(choices);
            var matching = previous == null ? null : findChoice(previous.getId());
            messageChoice.getSelectionModel().clearSelection();
            messageChoice.setValue(matching);
            if (previous != null && matching == null) {
                messagePinned = false;
                feedbackLabel.setText("That message is no longer available. Choose another message.");
            } else if (previous == null && !choices.isEmpty()) {
                feedbackLabel.setText("");
            }
        }
        boolean empty = choices.isEmpty();
        emptyMessageLabel.setVisible(empty);
        messageChoice.setDisable(empty || messagePinned);
        submitReportButton.setDisable(empty);
    }

    public void present(Message message) {
        Message choice = findChoice(message.getId());
        if (choice == null) {
            feedbackLabel.setText("That message is no longer available to report.");
            return;
        }
        messagePinned = true;
        messageChoice.setValue(choice);
        messageChoice.setDisable(true);
    }

    private Message findChoice(long id) {
        return messageChoice.getItems().stream().filter(message -> message.getId() == id).findFirst().orElse(null);
    }

    private String describe(Message message) {
        String title = chat.getConversations().stream().filter(c -> c.getId() == message.getConversationId())
                .findFirst().map(chat::titleOf).orElse("Conversation");
        String sender = social.findUser(message.getSenderId()).map(UserAccount::getDisplayName)
                .orElse("Account #" + message.getSenderId());
        String preview = message.isReadable() ? message.getContent().replaceAll("\\s+", " ").strip() : "Encrypted message";
        if (preview.length() > 80) preview = preview.substring(0, 80) + "…";
        return title + " · " + sender + " · " + MESSAGE_TIME.format(message.getSentAt()) + " — " + preview;
    }

    @FXML
    private void submit() {
        var message = messageChoice.getValue();
        if (message == null) {
            feedbackLabel.setText("Choose a message");
            return;
        }
        String reason = reasonField.getText().strip();
        if (reason.isEmpty()) {
            feedbackLabel.setText("Enter a reason for the report.");
            return;
        }
        ServiceTasks.run(reports, feedbackLabel, "Submitting report…",
                () -> reports.submitReport(message.getId(), message.getSenderId(), reason), result -> {
                    if (result.isSuccess()) messageChoice.getScene().getWindow().hide();
                    else feedbackLabel.setText(result.errors().get(0).message());
                });
    }

    @FXML
    private void cancel() {
        messageChoice.getScene().getWindow().hide();
    }
}
