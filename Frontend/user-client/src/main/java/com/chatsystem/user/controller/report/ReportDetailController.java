package com.chatsystem.user.controller.report;

import com.chatsystem.shared.ui.DisplayDates;

import com.chatsystem.shared.service.ReportService;
import com.chatsystem.shared.ui.ServiceTasks;
import com.chatsystem.shared.model.status.ReportStatus;
import com.chatsystem.user.navigation.*;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

public final class ReportDetailController {
    private final ReportService reports;
    private final UserNavigator nav;
    @FXML private Label reportIdLabel, reportReasonLabel, reportStatusLabel, reportTargetLabel, reportProgressLabel, reportTimelineLabel;

    public ReportDetailController(ReportService reports, UserNavigator nav) { this.reports = reports; this.nav = nav; }

    public void present(long id) {
        ServiceTasks.latest(reports, reportTimelineLabel, "Loading report…", () -> {
            try { reports.refreshReport(id); return true; }
            catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
        }, ignored -> {
            var report = reports.getReports().stream().filter(value -> value.getId() == id).findFirst().orElse(null);
            if (report == null) { reportReasonLabel.setText("Report unavailable"); return; }
            reportIdLabel.setText("Report #" + report.getId()); reportReasonLabel.setText(report.getReason());
            reportStatusLabel.textProperty().bind(report.statusProperty().asString());
            reportTargetLabel.setText("@" + report.getReportedUsername() + " · account #" + report.getReportedUserId() + " · message #" + report.getMessageId());
            reportProgressLabel.setText(report.getStatus() == ReportStatus.PENDING ? "Awaiting moderation" : report.getAction());
            reportTimelineLabel.setText("Submitted " + DisplayDates.utc(report.getCreatedAt())
                    + (report.getStatus() == ReportStatus.PENDING ? "" : "\n" + report.getReviewNotes()));
        });
    }

    @FXML private void back() { nav.navigate(ViewRequest.of(UserRoute.SPAM_REPORTS)); }
}
