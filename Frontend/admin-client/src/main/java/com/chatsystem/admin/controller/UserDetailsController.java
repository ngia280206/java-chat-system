package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.admin.ui.AdminAccountDialogs;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import com.chatsystem.shared.validation.*;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.*;

public final class UserDetailsController {
    private final AdminService service;
    private final AdminNavigator navigator;
    private long id;
    @FXML private Label initialsLabel, nameLabel, emailLabel, statusLabel, createdLabel, usernameLabel, addressLabel, birthLabel, genderLabel, feedbackLabel;
    @FXML private Button backButton, restrictButton, historyButton, editButton, passwordButton, deleteButton;
    @FXML private ListView<LoginEvent> historyList;
    @FXML private ListView<ActivityEvent> activityList;
    @FXML private ListView<UserAccount> friendsList;

    public UserDetailsController(AdminService service, AdminNavigator navigator) { this.service = service; this.navigator = navigator; }

    @FXML private void initialize() {
        activityList.setCellFactory(view -> new com.chatsystem.admin.ui.cell.ActivityEventCell());
        historyList.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(LoginEvent event, boolean empty) {
                super.updateItem(event, empty);
                setText(empty || event == null ? null : com.chatsystem.shared.ui.DisplayDates.utcTimestamp(event.loggedInAt()) + " · " + event.device() + " · " + event.location());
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
        deleteButton.setOnAction(event -> confirmDelete());
        restrictButton.setOnAction(event -> confirmRestriction());
    }

    public void present(long userId) {
        id = userId;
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
        birthLabel.setText("Date of birth · " + (user.getDateOfBirth() == null ? "Not supplied" : com.chatsystem.shared.ui.DisplayDates.date(user.getDateOfBirth())));
        genderLabel.setText("Gender · " + user.getGender()); createdLabel.setText("Joined " + com.chatsystem.shared.ui.DisplayDates.utcTimestamp(user.getCreatedAt()));
        statusLabel.setText(user.getStatus().name()); restrictButton.setText(user.getStatus() == UserStatus.LOCKED ? "Unlock user" : "Restrict user");
        boolean deleted = user.getStatus() == UserStatus.DELETED;
        editButton.setDisable(deleted); passwordButton.setDisable(deleted); deleteButton.setDisable(deleted); restrictButton.setDisable(deleted);
        friendsList.setItems(FXCollections.observableArrayList(service.getFriendIds(id).stream()
                .map(friend -> service.getUser(friend).orElse(null)).filter(Objects::nonNull).toList()));
        historyList.setItems(FXCollections.observableArrayList(service.getLoginHistory(id)));
        activityList.setItems(FXCollections.observableArrayList(service.getUserActivity(id)));
        feedbackLabel.setText("");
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
        String reason = null;
        if (user.getStatus() == UserStatus.LOCKED) {
            if (!confirm("Unlock " + user.getDisplayName() + "?")) return;
        } else {
            var dialog = new TextInputDialog();
            dialog.initOwner(restrictButton.getScene().getWindow());
            dialog.initModality(javafx.stage.Modality.WINDOW_MODAL);
            dialog.setTitle("Restrict user");
            dialog.setHeaderText("Restrict " + user.getDisplayName() + "?");
            dialog.setContentText("Moderation decision (required):");
            dialog.getDialogPane().getStylesheets().add(navigator.stylesheet());
            var ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
            ok.disableProperty().bind(dialog.getEditor().textProperty().isEmpty()
                    .or(javafx.beans.binding.Bindings.createBooleanBinding(
                            () -> dialog.getEditor().getText().isBlank(), dialog.getEditor().textProperty())));
            var entered = dialog.showAndWait();
            if (entered.isEmpty()) return;
            reason = entered.get();
        }
        String decision = reason;
        ServiceTasks.run(service, feedbackLabel, "Updating account...", () -> toggleRestriction(true, decision), result -> {
            render(); feedbackLabel.setText(result.isSuccess() ? "Account updated" : result.errors().get(0).message());
        });
    }

    public ValidationResult<Void> toggleRestriction(boolean confirmed) { return toggleRestriction(confirmed, null); }

    public ValidationResult<Void> toggleRestriction(boolean confirmed, String reason) {
        if (!confirmed) return ValidationResult.failure(List.of(ValidationError.global("Confirmation required")));
        UserAccount user = service.getUser(id).orElse(null);
        if (user == null) return ValidationResult.failure(List.of(ValidationError.global("User is unavailable")));
        var result = user.getStatus() == UserStatus.LOCKED ? service.unlockUser(id) : service.lockUser(id, reason);
        if (!(service instanceof RemoteService)) render();
        return result;
    }
}
