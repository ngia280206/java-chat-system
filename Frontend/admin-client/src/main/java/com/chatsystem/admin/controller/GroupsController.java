package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.admin.ui.cell.AdminGroupCell;
import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.*;

public final class GroupsController implements DisposableController {
    private final AdminService service;
    private final AdminNavigator navigator;
    private final ObservableList<Conversation> results = FXCollections.observableArrayList();
    private final javafx.beans.InvalidationListener refreshListener = ignored -> refresh();
    private String query = "";
    private AdminService.GroupSort sort = AdminService.GroupSort.MEMBER_COUNT;
    private boolean disposed;
    private record GroupResults(List<Conversation> groups, long flagged) { }
    @FXML private TextField searchField;
    @FXML private ListView<Conversation> groupList;
    @FXML private Label emptyLabel, totalMetric, membersMetric, flaggedMetric, feedbackLabel;
    @FXML private MenuButton sortButton;

    public GroupsController(AdminService service, AdminNavigator navigator) {
        this.service = service; this.navigator = navigator;
        if (!(service instanceof RemoteService)) { service.getGroups().addListener(refreshListener); refresh(); }
    }

    @FXML private void initialize() {
        searchField.textProperty().addListener((obs, before, value) -> setQuery(value));
        groupList.setItems(results); groupList.setCellFactory(view -> new AdminGroupCell(service, this::open));
        for (var value : AdminService.GroupSort.values()) {
            MenuItem item = new MenuItem(value.name().toLowerCase().replace('_', ' '));
            item.setOnAction(event -> setSort(value)); sortButton.getItems().add(item);
        }
        refresh();
    }

    public ObservableList<Conversation> results() { return FXCollections.unmodifiableObservableList(results); }
    public void setQuery(String value) { query = Objects.requireNonNullElse(value, ""); refresh(); }
    public void setSort(AdminService.GroupSort value) { sort = Objects.requireNonNull(value); refresh(); }
    public void open(long id) { navigator.navigate(ViewRequest.group(id)); }

    private GroupResults find(String text, AdminService.GroupSort order) {
        List<Conversation> all = new ArrayList<>();
        for (int page = 0; ; page++) {
            List<Conversation> next = service.searchGroups(text, order, page, 100);
            all.addAll(next); if (next.size() < 100) break;
        }
        long flagged = all.stream().filter(group -> !service.searchReportsForConversation(group.getId(), "", null,
                com.chatsystem.shared.service.ReportService.ReportSort.NEWEST, 0, 1).isEmpty()).count();
        return new GroupResults(all, flagged);
    }

    private void refresh() {
        if (disposed) return;
        String text = query; var order = sort;
        if (!(service instanceof RemoteService)) { render(find(text, order)); return; }
        if (feedbackLabel != null) ServiceTasks.latest(service, feedbackLabel, "Loading groups…", () -> find(text, order), this::render);
    }

    private void render(GroupResults result) {
        if (disposed) return;
        List<Conversation> found = result.groups();
        results.setAll(found);
        if (emptyLabel == null) return;
        emptyLabel.setVisible(found.isEmpty()); emptyLabel.setManaged(found.isEmpty());
        sortButton.setText("Sort " + sort.name().toLowerCase().replace('_', ' '));
        totalMetric.setText(Integer.toString(found.size()));
        membersMetric.setText(Integer.toString(found.stream().mapToInt(group -> service.getGroupMembers(group.getId()).size()).sum()));
        flaggedMetric.setText(Long.toString(result.flagged()));
        feedbackLabel.setText("");
    }

    @Override public void dispose() { disposed = true; service.getGroups().removeListener(refreshListener); }
}
