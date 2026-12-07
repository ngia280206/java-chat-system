package com.chatsystem.user.controller.report;

import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.service.*;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

public final class NewReportDialogController {

    private final javafx.beans.InvalidationListener accessChanges = ignored -> pruneChoices();
    private boolean accessible(Message message) {
        return chat.getConversations().stream().anyMatch(c -> c.getId() == message.getConversationId());
    }
    private void pruneChoices() {
        if (messageChoice == null) return;
        Message selected = messageChoice.getValue();
        messageChoice.getItems().removeIf(message -> !accessible(message));
        if (selected != null && !accessible(selected)) {
            messageChoice.setValue(null); messageChoice.setDisable(false);
            feedbackLabel.setText("Conversation access changed. Choose an available message.");
        }
    }
    private final ReportService reports;
    private final ChatService chat;
    private com.chatsystem.shared.session.UserSession session;
    @FXML
    private ComboBox<Message> messageChoice;
    @FXML
    private TextArea reasonField;
    @FXML
    private Label feedbackLabel;

    public NewReportDialogController(ReportService r, ChatService c) {
        reports = r;
        chat = c;
    }

    public NewReportDialogController(ReportService r, ChatService c, com.chatsystem.shared.session.UserSession session) {
        this(r, c); this.session = session;
    }

    public void present(Message message) {
        if (!accessible(message)) return;
        if (!messageChoice.getItems().contains(message)) messageChoice.getItems().add(message);
        messageChoice.setValue(message);
        messageChoice.setDisable(true);
    }

    @FXML
    private void initialize() {
        var visible = chat.getConversations().stream().flatMap(c -> chat.getMessages(c.getId()).stream())
                .filter(message -> session == null || session.getCurrentUser() == null
                        || message.getSenderId() != session.getCurrentUser().getId()).toList();
        messageChoice.setItems(FXCollections.observableArrayList(visible));
        chat.getConversations().addListener(new javafx.beans.WeakInvalidationListener(accessChanges));
        messageChoice.setConverter(new StringConverter<>() {
            public String toString(Message m) {
                return m == null ? "" : "Message from member " + m.getSenderId() + ": " + m.getContent() + " (" + m.getSentAt() + ")";
            }

            public Message fromString(String s) {
                return null;
            }
        });
    }

    @FXML
    private void submit() {
        var message = messageChoice.getValue();
        if (message == null) {
            feedbackLabel.setText("Choose a message");
            return;
        }
        String reason = reasonField.getText();
        com.chatsystem.shared.ui.ServiceTasks.run(reports, feedbackLabel, "Submitting report…",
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
