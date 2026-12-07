package com.chatsystem.user.controller.chat;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.service.*;
import com.chatsystem.user.navigation.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

public final class NewConversationDialogController {

    private final ChatService chat;
    private final AdminService directory;
    private final UserNavigator nav;
    private final SocialService social;
    @FXML
    private ComboBox<UserAccount> recipientChoice;
    @FXML private Button quickConnectButton;
    @FXML private void quickConnect() { recipientChoice.getScene().getWindow().hide(); nav.quickConnect(); }
    @FXML
    private TextField recipientSearchField;
    @FXML
    private Label feedbackLabel;

    public NewConversationDialogController(ChatService c, AdminService d, UserNavigator n) {
        this(c, d, null, n);
    }

    public NewConversationDialogController(ChatService c, AdminService d, SocialService s, UserNavigator n) {
        chat = c;
        directory = d;
        social = s;
        nav = n;
    }

    @FXML
    private void initialize() {
        quickConnectButton.setVisible(nav.entities().isAvailable() && nav.entities().scope().getEntityId() == 0);
        quickConnectButton.setManaged(quickConnectButton.isVisible());
        if (quickConnectButton.isManaged()) ((javafx.scene.layout.Region) quickConnectButton.getParent()).setPrefHeight(300);
        var filtered = new javafx.collections.transformation.FilteredList<>(social == null ? directory.getUsers() : social.getDiscoverableUsers());
        recipientChoice.setItems(filtered);
        recipientChoice.setConverter(names());
        recipientSearchField.textProperty().addListener((o, a, q) -> {
            String text = q.strip().toLowerCase(java.util.Locale.ROOT).replaceFirst("^@", "");
            filtered.setPredicate(u -> u.getDisplayName().toLowerCase(java.util.Locale.ROOT).contains(text)
                    || u.getUsername().toLowerCase(java.util.Locale.ROOT).contains(text));
        });
    }

    @FXML
    private void submit() {
        var user = recipientChoice.getValue();
        if (user == null) {
            feedbackLabel.setText("Choose a recipient");
            return;
        }
        com.chatsystem.user.ui.ServiceTasks.run(chat, feedbackLabel, "Opening conversation…",
                () -> chat.startConversation(user.getId()), r -> {
                    if (r.isSuccess()) {
                        recipientChoice.getScene().getWindow().hide();
                        nav.navigate(ViewRequest.conversation(UserRoute.CHAT_PRIVATE, r.value().orElseThrow().getId()));
                    } else feedbackLabel.setText(r.errors().get(0).message());
                });
    }

    @FXML
    private void cancel() {
        recipientChoice.getScene().getWindow().hide();
    }

    public static StringConverter<UserAccount> names() {
        return new StringConverter<>() {
            public String toString(UserAccount u) {
                return u == null ? "" : u.getDisplayName() + " (@" + u.getUsername() + ")";
            }

            public UserAccount fromString(String s) {
                return null;
            }
        };
    }
}
