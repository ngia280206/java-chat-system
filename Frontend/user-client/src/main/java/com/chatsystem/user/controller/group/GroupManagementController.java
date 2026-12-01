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
    private final java.util.Set<Long> observedGroups = new java.util.HashSet<>();
    private final javafx.beans.InvalidationListener memberChanges = ignored -> updateMemberMetric();
    private final javafx.beans.InvalidationListener groupChanges = ignored -> updateMemberMetric();

    public GroupManagementController(GroupService g, UserNavigator n) {
        groups = g;
        nav = n;
    }

    @FXML
    private void initialize() {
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
