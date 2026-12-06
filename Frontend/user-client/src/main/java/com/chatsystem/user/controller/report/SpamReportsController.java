package com.chatsystem.user.controller.report;

import com.chatsystem.shared.model.SpamReport;
import com.chatsystem.shared.model.status.ReportStatus;
import com.chatsystem.shared.service.ReportService;
import com.chatsystem.shared.ui.ServiceTasks;
import com.chatsystem.user.navigation.*;
import com.chatsystem.user.ui.cell.ReportCell;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.*;

public final class SpamReportsController {
    private final ReportService reports;
    private final UserNavigator nav;
    @FXML private TextField reportSearchField;
    @FXML private ChoiceBox<String> statusChoice;
    @FXML private ChoiceBox<ReportService.ReportSort> sortChoice;
    @FXML private ListView<SpamReport> reportList;
    @FXML private Label reportEmptyLabel, submittedMetric, pendingMetric, reviewedMetric, feedbackLabel;

    public SpamReportsController(ReportService reports, UserNavigator nav) { this.reports = reports; this.nav = nav; }

    @FXML private void initialize() {
        submittedMetric.textProperty().bind(javafx.beans.binding.Bindings.size(reports.getReports()).asString());
        pendingMetric.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(() ->
                Long.toString(reports.getReports().stream().filter(r -> r.getStatus() == ReportStatus.PENDING).count()), reports.getReports()));
        reviewedMetric.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(() ->
                Long.toString(reports.getReports().stream().filter(r -> r.getStatus() != ReportStatus.PENDING).count()), reports.getReports()));
        reportList.setCellFactory(view -> new ReportCell());
        statusChoice.getItems().setAll("Status: all", "PENDING", "REVIEWED", "DISMISSED");
        statusChoice.setValue("Status: all");
        sortChoice.getItems().setAll(ReportService.ReportSort.values()); sortChoice.setValue(ReportService.ReportSort.NEWEST);
        statusChoice.valueProperty().addListener((o, a, b) -> search()); sortChoice.valueProperty().addListener((o, a, b) -> search());
        reports.getReports().addListener((ListChangeListener<SpamReport>) change -> {
            while (change.next()) {
                if (change.wasAdded() || change.wasRemoved()) {
                    search();
                    break;
                }
            }
        });
        refresh();
    }

    private void refresh() {
        ServiceTasks.latest(reports, feedbackLabel, "Loading report history…", () -> {
            try { reports.refresh(); return true; }
            catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
        }, ignored -> search());
    }

    @FXML private void search() {
        String query = reportSearchField.getText();
        ReportStatus status = "Status: all".equals(statusChoice.getValue()) ? null : ReportStatus.valueOf(statusChoice.getValue());
        ReportService.ReportSort sort = sortChoice.getValue();
        ServiceTasks.latest(reports, feedbackLabel, "Searching reports…", () -> {
            List<SpamReport> all = new ArrayList<>();
            for (int page = 0; ; page++) {
                List<SpamReport> next = reports.searchReports(query, status, sort, page, 200);
                all.addAll(next); if (next.size() < 200) return all;
            }
        }, found -> {
            reportList.setItems(FXCollections.observableArrayList(found));
            reportEmptyLabel.setVisible(found.isEmpty()); reportEmptyLabel.setManaged(found.isEmpty()); feedbackLabel.setText("");
        });
    }

    @FXML private void create() { nav.showDialog("/fxml/dialogs/new-report.fxml", "New report").setOnHidden(event -> refresh()); }
    @FXML private void open() {
        SpamReport selected = reportList.getSelectionModel().getSelectedItem();
        if (selected != null) nav.navigate(ViewRequest.report(selected.getId()));
    }
}
