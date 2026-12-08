package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.admin.ui.DisabledControlSupport;
import com.chatsystem.admin.ui.cell.ModerationCaseCell;
import com.chatsystem.shared.model.SpamReport;
import com.chatsystem.shared.model.status.ReportStatus;
import com.chatsystem.shared.service.*;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.collections.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import java.time.*;
import java.util.*;

public final class ModerationController implements DisposableController {
    private final AdminService service;
    private final AdminNavigator navigator;
    private final ObservableList<SpamReport> results = FXCollections.observableArrayList();
    private final javafx.beans.InvalidationListener refreshListener = ignored -> refresh();
    private String query = "";
    private ReportStatus status;
    private ReportService.ReportSort sort = ReportService.ReportSort.NEWEST;
    private LocalDate from, until;
    private boolean disposed;
    @FXML private TextField searchField, reportedUsernameField;
    @FXML private ListView<SpamReport> caseList;
    @FXML private Label emptyLabel, dateFeedbackLabel, pendingMetric, reviewedMetric, resolvedMetric;
    @FXML private MenuButton statusButton, sortButton;
    @FXML private DatePicker fromDate, toDate;
    @FXML private Button applyDatesButton, clearDatesButton, exportButton;
    @FXML private StackPane exportWrapper;

    public ModerationController(AdminService service, AdminNavigator navigator) {
        this.service = service; this.navigator = navigator;
        if (!(service instanceof RemoteService)) { service.getReports().addListener(refreshListener); refresh(); }
    }

    @FXML private void initialize() {
        com.chatsystem.shared.ui.DisplayDates.configure(fromDate);
        com.chatsystem.shared.ui.DisplayDates.configure(toDate);
        caseList.setItems(results); caseList.setCellFactory(view -> new ModerationCaseCell(service, this::open));
        searchField.textProperty().addListener((obs, before, text) -> setQuery(text));
        reportedUsernameField.textProperty().addListener((obs, before, text) -> refresh());
        MenuItem all = new MenuItem("All statuses");
        all.setOnAction(event -> setStatus(null)); statusButton.getItems().add(all);
        for (var value : ReportStatus.values()) {
            MenuItem item = new MenuItem(value.name()); item.setOnAction(event -> setStatus(value)); statusButton.getItems().add(item);
        }
        for (var value : ReportService.ReportSort.values()) {
            MenuItem item = new MenuItem(value.name()); item.setOnAction(event -> setSort(value)); sortButton.getItems().add(item);
        }
        applyDatesButton.setOnAction(event -> {
            if (fromDate.getValue() != null && toDate.getValue() != null && fromDate.getValue().isAfter(toDate.getValue())) {
                dateFeedbackLabel.setText("From date must be before To date"); return;
            }
            from = fromDate.getValue(); until = toDate.getValue(); refresh();
        });
        clearDatesButton.setOnAction(event -> { fromDate.setValue(null); toDate.setValue(null); from = null; until = null; refresh(); });
        DisabledControlSupport.install(exportButton, exportWrapper, "Report log export is unavailable.");
        refresh();
    }

    public ObservableList<SpamReport> results() { return FXCollections.unmodifiableObservableList(results); }
    public void setQuery(String value) { query = Objects.requireNonNullElse(value, ""); refresh(); }
    public void setStatus(ReportStatus value) { status = value; refresh(); }
    public void setSort(ReportService.ReportSort value) { sort = Objects.requireNonNull(value); refresh(); }
    public void open(long id) { navigator.navigate(ViewRequest.report(id)); }

    private void refresh() {
        if (disposed) return;
        String username = reportedUsernameField == null ? "" : reportedUsernameField.getText();
        var group = navigator.moderationGroupFilter();
        AdminService.ReportFilter filter = new AdminService.ReportFilter(query, username, status == null ? null : status.name(),
                from == null ? null : from.atStartOfDay().toInstant(ZoneOffset.UTC),
                until == null ? null : until.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC),
                sort.name(), group.isPresent() ? group.getAsLong() : null, 0, 200);
        if (!(service instanceof RemoteService)) { render(find(filter)); return; }
        if (dateFeedbackLabel != null) ServiceTasks.latest(service, dateFeedbackLabel, "Loading reports…", () -> find(filter), this::render);
    }

    private List<SpamReport> find(AdminService.ReportFilter filter) {
        List<SpamReport> all = new ArrayList<>();
        for (int page = 0; ; page++) {
            List<SpamReport> next = service.searchReports(new AdminService.ReportFilter(filter.query(), filter.reportedUsername(),
                    filter.status(), filter.from(), filter.until(), filter.sort(), filter.conversationId(), page, 200));
            all.addAll(next); if (next.size() < 200) return all;
        }
    }

    private void render(List<SpamReport> found) {
        if (disposed) return;
        results.setAll(found);
        if (emptyLabel == null) return;
        emptyLabel.setVisible(found.isEmpty()); emptyLabel.setManaged(found.isEmpty());
        statusButton.setText(status == null ? "All statuses" : status.name()); sortButton.setText(sort.name());
        pendingMetric.setText(Long.toString(found.stream().filter(report -> report.getStatus() == ReportStatus.PENDING).count()));
        reviewedMetric.setText(Long.toString(found.stream().filter(report -> report.getStatus() == ReportStatus.REVIEWED).count()));
        resolvedMetric.setText(Long.toString(found.stream().filter(report -> report.getStatus() != ReportStatus.PENDING).count()));
        dateFeedbackLabel.setText("");
    }

    @Override public void dispose() { disposed = true; service.getReports().removeListener(refreshListener); }
}
