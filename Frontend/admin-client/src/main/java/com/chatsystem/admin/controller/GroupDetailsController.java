package com.chatsystem.admin.controller;

import com.chatsystem.shared.ui.DisplayDates;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.admin.ui.DisabledControlSupport;
import com.chatsystem.admin.ui.cell.AdminMemberCell;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;

public final class GroupDetailsController implements DisposableController {
    private final AdminService service;
    private final AdminNavigator navigator;
    private final ObservableList<ConversationMember> members = FXCollections.observableArrayList();
    private long id;
    private boolean disposed;
    private final javafx.beans.InvalidationListener refreshListener = ignored -> { if (id > 0) render(); };
    @FXML private Label nameLabel, descriptionLabel, ownerLabel, createdLabel, feedbackLabel;
    @FXML private Button backButton, moderationButton, exportButton;
    @FXML private StackPane exportWrapper;
    @FXML private ListView<ConversationMember> memberList;
    @FXML private ListView<ActivityEvent> activityList;

    public GroupDetailsController(AdminService service, AdminNavigator navigator) {
        this.service = service; this.navigator = navigator;
        if (!(service instanceof RemoteService)) service.getGroups().addListener(refreshListener);
    }

    @FXML private void initialize() {
        activityList.setCellFactory(view -> new com.chatsystem.admin.ui.cell.ActivityEventCell());
        backButton.setOnAction(event -> navigator.navigate(ViewRequest.of(AdminRoute.GROUPS)));
        moderationButton.setOnAction(event -> openModerationHistory());
        memberList.setItems(members); memberList.setCellFactory(view -> new AdminMemberCell(service));
        DisabledControlSupport.install(exportButton, exportWrapper, exportReason());
    }

    public void present(long groupId) {
        id = groupId;
        if (!(service instanceof RemoteService)) { render(); return; }
        ServiceTasks.latest(service, feedbackLabel, "Loading group…", () -> {
            try { service.loadGroup(groupId); return true; }
            catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
        }, ignored -> render());
    }

    private void render() {
        if (disposed) return;
        Conversation group = service.getGroup(id).orElse(null);
        if (group == null) return;
        members.setAll(service.getGroupMembers(id));
        if (nameLabel == null) return;
        nameLabel.setText(group.getName()); descriptionLabel.setText(group.getDescription());
        ownerLabel.setText("Owner · " + service.getUser(group.getCreatedBy()).map(UserAccount::getDisplayName).orElse("Account #" + group.getCreatedBy()));
        createdLabel.setText("Created " + DisplayDates.utc(group.getCreatedAt()));
        activityList.setItems(FXCollections.observableArrayList(service.getGroupActivity(id)));
        feedbackLabel.setText("");
    }

    public ObservableList<ConversationMember> members() { return FXCollections.unmodifiableObservableList(members); }
    public void openModerationHistory() { navigator.showModerationForGroup(id); }
    public String exportReason() { return "Group member export is unavailable."; }
    @Override public void dispose() { disposed = true; service.getGroups().removeListener(refreshListener); }
}
