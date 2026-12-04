package com.chatsystem.user.controller.group;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.service.*;
import com.chatsystem.user.controller.chat.NewConversationDialogController;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public final class InviteMembersDialogController {

    private final GroupService groups;
    private final javafx.collections.ObservableList<UserAccount> candidates;
    @FXML private Label dialogTitle;
    @FXML private Button submitInviteButton;
    private long id;
    @FXML
    private ComboBox<UserAccount> memberChoice;
    @FXML
    private Label feedbackLabel;

    public InviteMembersDialogController(GroupService g, AdminService d) {
        groups = g;
        candidates = d.getUsers();
    }

    public InviteMembersDialogController(GroupService g, SocialService social) {
        groups = g;
        candidates = social.getDiscoverableUsers();
    }

    @FXML
    private void initialize() {
        memberChoice.setItems(candidates);
        if (groups.usesDirectMembership()) {
            dialogTitle.setText("Add member");
            submitInviteButton.setText("Add");
        }
        memberChoice.setConverter(NewConversationDialogController.names());
    }

    public void present(long groupId) {
        id = groupId;
        memberChoice.setItems(candidates.filtered(user -> groups.getMembers(id).stream()
                .noneMatch(member -> member.getUserId() == user.getId())));
    }

    @FXML
    private void submit() {
        var member = memberChoice.getValue();
        if (member == null) {
            feedbackLabel.setText("Choose a member");
            return;
        }
        com.chatsystem.user.ui.ServiceTasks.run(groups, feedbackLabel, "Updating membership…",
                () -> groups.addMember(id, member.getId()), result -> {
                    if (result.isSuccess()) memberChoice.getScene().getWindow().hide();
                    else feedbackLabel.setText(result.errors().get(0).message());
                });
    }

    @FXML
    private void cancel() {
        memberChoice.getScene().getWindow().hide();
    }
}
