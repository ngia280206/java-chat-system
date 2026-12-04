package com.chatsystem.user.controller.group;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.service.GroupService;
import com.chatsystem.user.navigation.*;
import com.chatsystem.user.ui.cell.GroupCell;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public final class GroupManagementController {

    private final GroupService groups;
    private final UserNavigator nav;
    @FXML
    private ListView<Conversation> groupList;
    @FXML
    private Label groupManagementFeedback;
    @FXML private Label groupsMetric, invitationsMetric, membersMetric;
    @FXML private Button deviceButton;
    private final java.util.Set<Long> observedGroups = new java.util.HashSet<>();
    private final javafx.beans.InvalidationListener memberChanges = ignored -> updateMemberMetric();
    private final javafx.beans.InvalidationListener groupChanges = ignored -> updateMemberMetric();

    public GroupManagementController(GroupService g, UserNavigator n) {
        groups = g;
        nav = n;
    }

    @FXML
    private void initialize() {
        deviceButton.setVisible(groups.usesDirectMembership());
        deviceButton.setManaged(groups.usesDirectMembership());
        groupsMetric.textProperty().bind(javafx.beans.binding.Bindings.size(groups.getGroups()).asString());
        invitationsMetric.textProperty().bind(javafx.beans.binding.Bindings.size(groups.getInvitations()).asString());
        groups.getGroups().addListener(new javafx.beans.WeakInvalidationListener(groupChanges));
        updateMemberMetric();
        groupList.setItems(groups.getGroups());
        groupList.setCellFactory(x -> new GroupCell());
        groupList.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) {
                open();
        
            }});
    }

    @FXML private void showDevice() {
        com.chatsystem.user.ui.ServiceTasks.run(groups, groupManagementFeedback, "Verifying device…", groups::deviceIdentity, result -> {
            if (!result.isSuccess()) {
                groupManagementFeedback.setText(result.errors().get(0).message());
                return;
            }
            groupManagementFeedback.setText("");
            var dialog = new Alert(Alert.AlertType.INFORMATION);
            dialog.initOwner(groupList.getScene().getWindow());
            dialog.setTitle("Verified device");
            dialog.setHeaderText("Share this fingerprint through an independent channel");
            TextArea identity = new TextArea(result.value().orElseThrow());
            identity.setEditable(false);
            identity.setWrapText(true);
            identity.setPrefRowCount(4);
            dialog.getDialogPane().setContent(identity);
            dialog.showAndWait();
        });
    }

    private void updateMemberMetric() {
        for (Conversation group : groups.getGroups()) {
            if (observedGroups.add(group.getId())) groups.getMembers(group.getId()).addListener(new javafx.beans.WeakInvalidationListener(memberChanges));
        }
        membersMetric.setText(Integer.toString(groups.getGroups().stream().mapToInt(group -> groups.getMembers(group.getId()).size()).sum()));
    }

    @FXML
    private void open() {
        var g = groupList.getSelectionModel().getSelectedItem();
        if (g != null) {
            nav.navigate(ViewRequest.conversation(UserRoute.GROUP_DETAILS, g.getId())); 
        }else {
            groupManagementFeedback.setText("Choose a group");
    
        }}

    @FXML
    private void viewAll() {
        groupList.scrollTo(0);
        groupList.getSelectionModel().clearSelection();
    }

    @FXML
    private void manage() {
        open();
    }

    @FXML
    private void create() {
        nav.showDialog("/fxml/dialogs/create-group.fxml", "Create group");
    }

    @FXML
    private void invitations() {
        nav.navigate(ViewRequest.of(UserRoute.GROUP_INVITATIONS));
    }
}
