package com.chatsystem.user.controller.social;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.service.SocialService;
import com.chatsystem.user.ui.cell.BlockedUserCell;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

public final class BlockedUsersController {

    private final SocialService social;
    private UserAccount pending;
    @FXML private Button unblockButton;
    @FXML
    private ListView<UserAccount> blockedList;
    @FXML
    private Label blockedFeedbackLabel;
    @FXML
    private HBox unblockConfirmationBar;

    public BlockedUsersController(SocialService social) {
        this.social = social;
    }

    @FXML
    private void initialize() {
        com.chatsystem.user.ui.SelectionActions.showWhenSelected(unblockButton,blockedList);
        blockedList.setItems(social.getBlockedUsers());
        blockedList.setPlaceholder(new Label("No blocked accounts"));
        blockedList.setCellFactory(ignored -> new BlockedUserCell(this::requestUnblock));
    }

    @FXML
    private void requestUnblock() {
        requestUnblock(blockedList.getSelectionModel().getSelectedItem());
    }

    private void requestUnblock(UserAccount user) {
        pending = user;
        if (pending == null) {
            feedback("Choose a blocked user");
            return;
        }
        unblockConfirmationBar.setManaged(true);
        unblockConfirmationBar.setVisible(true);
    }

    @FXML
    private void confirmUnblock() {
        if (pending != null) {
            long id = pending.getId();
            com.chatsystem.user.ui.ServiceTasks.run(social, blockedFeedbackLabel, "Unblocking user…",
                    () -> social.unblockUser(id), result -> feedback(result.isSuccess() ? "User unblocked" : result.errors().get(0).message()));
        }
        cancelUnblock();
    }

    @FXML
    void cancelUnblock() {
        pending = null;
        unblockConfirmationBar.setManaged(false);
        unblockConfirmationBar.setVisible(false);
    }

    private void feedback(String text) {
        blockedFeedbackLabel.setText(text);
    }
}
