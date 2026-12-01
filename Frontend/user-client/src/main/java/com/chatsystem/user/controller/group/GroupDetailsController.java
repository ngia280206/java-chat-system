package com.chatsystem.user.controller.group;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.GroupRole;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.user.navigation.*;
import com.chatsystem.user.ui.cell.GroupMemberCell;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;

public final class GroupDetailsController {

    private final GroupService groups;
    private final UserSession session;
    private final java.util.function.LongFunction<java.util.Optional<UserAccount>> directory;
    private final UserNavigator nav;
    private long id;
    private Runnable pending;
    @FXML
    private TextField nameField;
    @FXML
    private TextArea descriptionField;
    @FXML
    private ListView<ConversationMember> memberList;
    @FXML
    private Label groupFeedbackLabel, groupConfirmationLabel;
    @FXML
    private HBox groupConfirmationBar;
    @FXML private Button saveGroupButton, inviteMemberButton, leaveGroupButton, editGroupButton;

    public GroupDetailsController(GroupService g, UserSession s, AdminService d, UserNavigator n) {
        groups = g;
        session = s;
        directory = d::getUser;
        nav = n;
    }

    public GroupDetailsController(GroupService g, UserSession s, SocialService d, UserNavigator n) {
        groups = g; session = s; nav = n;
        directory = userId -> session.getCurrentUser() != null && session.getCurrentUser().getId() == userId
                ? java.util.Optional.of(session.getCurrentUser()) : d.findUser(userId);
    }

    @FXML
    private void initialize() {
        if (!groups.supportsManagement()) {
            nameField.setEditable(false); descriptionField.setEditable(false);
            saveGroupButton.setDisable(true); inviteMemberButton.setDisable(true); leaveGroupButton.setDisable(true);
            if (editGroupButton != null) editGroupButton.setDisable(true);
            feedback("Group editing, invitations and role changes are not available yet.");
        }
    }

    @FXML
    private void edit() {
        descriptionField.requestFocus();
    }

    @FXML
    private void save() {
        var r = groups.updateGroup(id, nameField.getText(), descriptionField.getText());
        feedback(r.isSuccess() ? "Group updated" : r.errors().get(0).message());
    }

    @FXML
    private void leave() {
        confirm("Leave this group?", () -> {
            var r = groups.leaveGroup(id);
            if (r.isSuccess()) {
                nav.navigate(ViewRequest.of(UserRoute.GROUP_MANAGEMENT)); 
            }else {
                feedback(r.errors().get(0).message());
        
            }});
    }

    @FXML
    private void confirmAction() {
        if (pending != null) {
            pending.run();
        
        }cancelAction();
    }

    @FXML
    private void cancelAction() {
        pending = null;
        groupConfirmationBar.setManaged(false);
        groupConfirmationBar.setVisible(false);
        memberList.refresh();
    }

    @FXML
    private void invite() {
        nav.showDialog("/fxml/dialogs/invite-members.fxml", "Invite member", c -> ((InviteMembersDialogController) c).present(id));
    }

    @FXML
    private void back() {
        nav.navigate(ViewRequest.of(UserRoute.GROUP_MANAGEMENT));
    }

    public void present(long groupId) {
        id = groupId;
        Conversation g = groups.getGroups().stream().filter(x -> x.getId() == id).findFirst().orElse(null);
        if (g == null) {
            feedback("Group is unavailable");
            return;
        }
        nameField.setText(g.getName());
        descriptionField.setText(g.getDescription());
        memberList.setItems(groups.getMembers(id));
        memberList.setCellFactory(x -> new GroupMemberCell(this::canManage, this::changeRole, this::requestRemove, this::isProtected, this::displayName));
        com.chatsystem.user.ui.ServiceTasks.run(groups, groupFeedbackLabel, "Loading members…", () -> {
            try { groups.refreshMembers(id); return true; }
            catch (java.io.IOException e) { throw new IllegalStateException(e); }
        }, ignored -> {
            memberList.refresh();
            feedback(groups.supportsManagement() ? "" : "Group editing, invitations and role changes are not available yet.");
        });
    }

    private String displayName(long userId) {
        return directory.apply(userId).map(UserAccount::getDisplayName).orElse("Account #" + userId);
    }

    private boolean canManage() {
        return groups.supportsManagement() && session.getCurrentUser() != null && groups.getMembers(id).stream()
                .anyMatch(m -> m.getUserId() == session.getCurrentUser().getId() && m.getRole() == GroupRole.ADMIN);
    }

    @FXML private void openChat() { nav.navigate(ViewRequest.conversation(UserRoute.CHAT_GROUP, id)); }

    private boolean isProtected(ConversationMember member) {
        return member.getRole() == GroupRole.ADMIN && groups.getMembers(id).stream().filter(m -> m.getRole() == GroupRole.ADMIN).count() <= 1;
    }

    private void changeRole(ConversationMember member, GroupRole role) {
        confirm("Change " + displayName(member.getUserId()) + " role to " + role + "?", () -> {
            var r = groups.changeRole(id, member.getUserId(), role);
            feedback(r.isSuccess() ? "Role updated" : r.errors().get(0).message());
            memberList.refresh();
        });
    }

    private void requestRemove(ConversationMember member) {
        confirm("Remove " + displayName(member.getUserId()) + "?", () -> {
            var r = groups.removeMember(id, member.getUserId());
            feedback(r.isSuccess() ? "Member removed" : r.errors().get(0).message());
        });
    }

    private void confirm(String text, Runnable r) {
        pending = r;
        groupConfirmationLabel.setText(text);
        groupConfirmationBar.setManaged(true);
        groupConfirmationBar.setVisible(true);
    }

    private void feedback(String t) {
        groupFeedbackLabel.setText(t);
    }
}
