package com.chatsystem.user.controller.group;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.service.GroupService;
import com.chatsystem.user.navigation.*;
import com.chatsystem.user.ui.DisabledControlSupport;
import com.chatsystem.user.ui.cell.GroupCell;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;

public final class GroupManagementController {

    private static final int PREVIEW_GROUP_COUNT = 4;
    private static final int PREVIEW_HEIGHT = 240;
    private static final int EXPANDED_HEIGHT = 440;

    private final GroupService groups;
    private final UserNavigator nav;
    private final ObservableList<Conversation> previewGroups = FXCollections.observableArrayList();
    private boolean expanded;
    @FXML
    private ListView<Conversation> groupList;
    @FXML
    private Label groupManagementFeedback;
    @FXML private Label groupsMetric, invitationsMetric, membersMetric, groupListTitle;
    @FXML private Button deviceButton, viewAllGroupsButton, invitationsButton;
    @FXML private StackPane invitationsWrapper;
    private final java.util.Set<Long> observedGroups = new java.util.HashSet<>();
    private final javafx.beans.InvalidationListener memberChanges = ignored -> updateMemberMetric();
    private final javafx.beans.InvalidationListener groupChanges = ignored -> {
        updatePreview();
        updateMemberMetric();
    };

    public GroupManagementController(GroupService g, UserNavigator n) {
        groups = g;
        nav = n;
    }

    @FXML
    private void initialize() {
        deviceButton.setVisible(groups.usesDirectMembership());
        deviceButton.setManaged(groups.usesDirectMembership());
        if (groups.usesDirectMembership()) {
            DisabledControlSupport.install(invitationsButton, invitationsWrapper,
                    "Group admins add members directly in Group details.");
        }
        groupsMetric.textProperty().bind(javafx.beans.binding.Bindings.size(groups.getGroups()).asString());
        invitationsMetric.textProperty().bind(javafx.beans.binding.Bindings.size(groups.getInvitations()).asString());
        groups.getGroups().addListener(new javafx.beans.WeakInvalidationListener(groupChanges));
        updateMemberMetric();
        updatePreview();
        groupList.setItems(previewGroups);
        groupList.setPrefHeight(PREVIEW_HEIGHT);
        groupList.setPlaceholder(new Label("You haven't joined any groups yet"));
        groupList.setCellFactory(x -> new GroupCell());
        groupList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && groupList.getSelectionModel().getSelectedItem() != null) open();
        });
        groupList.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                open();
                event.consume();
            }
        });
    }

    private void updatePreview() {
        var allGroups = groups.getGroups();
        var firstGroups = allGroups.subList(0, Math.min(allGroups.size(), PREVIEW_GROUP_COUNT));
        if (!previewGroups.equals(firstGroups)) previewGroups.setAll(firstGroups);
        viewAllGroupsButton.setDisable(allGroups.isEmpty() && !expanded);
    }

    @FXML private void showDevice() {
        com.chatsystem.user.ui.ServiceTasks.run(groups, groupManagementFeedback, "Verifying device…", groups::deviceIdentity, result -> {
            if (!result.isSuccess()) {
                groupManagementFeedback.setText(result.errors().get(0).message());
                return;
            }
            groupManagementFeedback.setText("");
            if (groupList.getScene() == null) return;
            var dialog = new Alert(Alert.AlertType.INFORMATION);
            dialog.getDialogPane().getStylesheets().add(nav.stylesheet());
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
        var selected = groupList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            groupManagementFeedback.setText("Select a group from the list first.");
            groupList.requestFocus();
            return;
        }
        nav.navigate(ViewRequest.conversation(UserRoute.GROUP_DETAILS, selected.getId()));
    }

    @FXML
    private void viewAll() {
        var selected = groupList.getSelectionModel().getSelectedItem();
        expanded = !expanded;
        groupList.setItems(expanded ? groups.getGroups() : previewGroups);
        groupList.setPrefHeight(expanded ? EXPANDED_HEIGHT : PREVIEW_HEIGHT);
        groupListTitle.setText(expanded ? "All groups" : "My groups");
        viewAllGroupsButton.setText(expanded ? "Show less" : "View all");
        viewAllGroupsButton.setDisable(previewGroups.isEmpty() && !expanded);
        if (selected != null && groupList.getItems().contains(selected)) {
            groupList.getSelectionModel().select(selected);
            groupList.scrollTo(selected);
        }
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
