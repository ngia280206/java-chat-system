package com.chatsystem.admin.controller;

import com.chatsystem.shared.ui.DisplayDates;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.admin.ui.AdminAccountDialogs;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.service.AuthService;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.*;

public final class UserDetailsController {
    private final AdminService service;
    private final AuthService auth;
    private final AdminNavigator navigator;
    private long id;
    @FXML private Label initialsLabel, nameLabel, emailLabel, statusLabel, createdLabel, usernameLabel, addressLabel, birthLabel, genderLabel, feedbackLabel;
    @FXML private Button backButton, restrictButton, historyButton, editButton, passwordButton, deleteButton;
    @FXML private Button resetPasswordButton;
    @FXML private Label passwordResetFeedback;
    @FXML private ListView<LoginEvent> historyList;
    @FXML private ListView<ActivityEvent> activityList;
    @FXML private ListView<UserAccount> friendsList;

    public UserDetailsController(AdminService service, AuthService auth, AdminNavigator navigator) {
        this.service = service;
        this.auth = auth;
        this.navigator = navigator;
    }

    @FXML private void initialize() {
        activityList.setCellFactory(view -> new com.chatsystem.admin.ui.cell.ActivityEventCell());
        historyList.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(LoginEvent event, boolean empty) {
                super.updateItem(event, empty);
                setText(empty || event == null ? null : DisplayDates.utc(event.loggedInAt()) + " · " + event.device() + " · " + event.location());
            }
        });
        friendsList.setPlaceholder(new Label("No friends to display"));
        friendsList.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(UserAccount user, boolean empty) {
                super.updateItem(user, empty); setText(empty || user == null ? null : user.getDisplayName() + " @" + user.getUsername());
            }
        });
        backButton.setOnAction(event -> navigator.navigate(ViewRequest.of(AdminRoute.USERS)));
        historyButton.setOnAction(event -> present(id));
        editButton.setOnAction(event -> service.getUser(id).ifPresent(user -> { AdminAccountDialogs.showEditor(service, user, navigator.stylesheet()); render(); }));
        passwordButton.setOnAction(event -> service.getUser(id).ifPresent(user -> AdminAccountDialogs.showPassword(service, user, navigator.stylesheet())));
        resetPasswordButton.setOnAction(event -> confirmPasswordReset());
        deleteButton.setOnAction(event -> confirmDelete());
        restrictButton.setOnAction(event -> confirmRestriction());
    }

    public void present(long userId) {
        id = userId;
        resetPasswordButton.disableProperty().unbind();
        resetPasswordButton.setDisable(true);
        if (!(service instanceof RemoteService)) { render(); return; }
        ServiceTasks.latest(service, feedbackLabel, "Loading account…", () -> {
            try { service.loadUser(userId); return true; }
            catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
        }, ignored -> render());
    }

    private void render() {
        UserAccount user = service.getUser(id).orElse(null);
        if (user == null || nameLabel == null) return;
        nameLabel.setText(user.getDisplayName()); emailLabel.setText(user.getEmail());
        initialsLabel.setText(com.chatsystem.admin.ui.cell.RowLayout.initials(user.getDisplayName()));
        usernameLabel.setText("@" + user.getUsername() + " · ID " + id);
        addressLabel.setText("Address · " + (user.getAddress().isBlank() ? "Not supplied" : user.getAddress()));
        birthLabel.setText("Date of birth · " + (user.getDateOfBirth() == null ? "Not supplied" : DisplayDates.date(user.getDateOfBirth())));
        genderLabel.setText("Gender · " + user.getGender()); createdLabel.setText("Joined " + DisplayDates.utc(user.getCreatedAt()));
        statusLabel.setText(user.getStatus().name()); restrictButton.setText(user.getStatus() == UserStatus.LOCKED ? "Unlock user" : "Restrict user");
        boolean deleted = user.getStatus() == UserStatus.DELETED;
        editButton.setDisable(deleted); passwordButton.setDisable(deleted); deleteButton.setDisable(deleted); restrictButton.setDisable(deleted);
        resetPasswordButton.disableProperty().bind(user.statusProperty().isNotEqualTo(UserStatus.ACTIVE)
                .or(passwordResetFeedback.disabledProperty()));
        friendsList.setItems(FXCollections.observableArrayList(service.getFriendIds(id).stream()
                .map(friend -> service.getUser(friend).orElse(null)).filter(Objects::nonNull).toList()));
        historyList.setItems(FXCollections.observableArrayList(service.getLoginHistory(id)));
        activityList.setItems(FXCollections.observableArrayList(service.getUserActivity(id)));
        feedbackLabel.setText("");
    }

    private void confirmPasswordReset() {
        UserAccount user = service.getUser(id).orElse(null);
        if (user == null || resetPasswordButton.isDisabled()) return;

        String email = user.getEmail();
        var reset = new ButtonType("Reset password", ButtonBar.ButtonData.OK_DONE);
        var dialog = new Alert(Alert.AlertType.CONFIRMATION,
                "A new password will be sent to " + email + ".", reset, ButtonType.CANCEL);
        dialog.initOwner(resetPasswordButton.getScene().getWindow());
        dialog.setTitle("Reset password");
        dialog.setHeaderText("Reset password for " + user.getDisplayName() + "?");
        dialog.getDialogPane().getStylesheets().add(navigator.stylesheet());
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != reset || user.getStatus() != UserStatus.ACTIVE) return;

        ServiceTasks.run(service, passwordResetFeedback, "Requesting password reset…",
                () -> auth.beginPasswordReset(email), result -> passwordResetFeedback.setText(result.isSuccess()
                        ? "Password reset requested for " + email + "." : result.errors().get(0).message()));
    }

    private boolean confirm(String message) {
        var dialog = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().getStylesheets().add(navigator.stylesheet());
        return dialog.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void confirmDelete() {
        UserAccount user = service.getUser(id).orElse(null);
        if (user == null || !confirm("Delete @" + user.getUsername() + "?")) return;
        ServiceTasks.run(service, feedbackLabel, "Deleting account…", () -> service.deleteUser(id), result -> {
            if (result.isSuccess()) navigator.navigate(ViewRequest.of(AdminRoute.USERS));
            else feedbackLabel.setText(result.errors().get(0).message());
        });
    }

    private void confirmRestriction() {
        UserAccount user = service.getUser(id).orElse(null);
        if (user == null) return;
        boolean unlock = user.getStatus() == UserStatus.LOCKED;
        long targetId = user.getId();
        String reason;
        if (unlock) {
            if (!confirm("Unlock " + user.getDisplayName() + "?")) return;
            reason = null;
        } else {
            TextInputDialog dialog = new TextInputDialog();
            dialog.initOwner(restrictButton.getScene().getWindow());
            dialog.initModality(javafx.stage.Modality.WINDOW_MODAL);
            dialog.setTitle("Restrict user");
            dialog.setHeaderText("Restrict " + user.getDisplayName() + "?");
            dialog.setContentText("Reason for restriction");
            dialog.getDialogPane().getStylesheets().add(navigator.stylesheet());
            dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(
                    javafx.beans.binding.Bindings.createBooleanBinding(
                            () -> dialog.getEditor().getText().isBlank(), dialog.getEditor().textProperty()));
            var decision = dialog.showAndWait();
            if (decision.isEmpty()) return;
            reason = decision.get();
        }
        ServiceTasks.run(service, feedbackLabel, "Updating account…",
                () -> unlock ? service.unlockUser(targetId) : service.lockUser(targetId, reason), result -> {
                    render();
                    feedbackLabel.setText(result.isSuccess() ? "Account updated" : result.errors().get(0).message());
                });
    }
}
