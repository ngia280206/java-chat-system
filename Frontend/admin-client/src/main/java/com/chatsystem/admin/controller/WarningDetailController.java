package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.ReportStatus;
import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.remote.RemoteService;
import com.chatsystem.shared.ui.ServiceTasks;
import com.chatsystem.shared.validation.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.io.IOException;
import java.util.*;

public final class WarningDetailController implements DisposableController {
    public enum Decision { REVIEW, DISMISS, WARN, SUSPEND }
    private final AdminService service;
    private final AdminNavigator navigator;
    private final javafx.beans.InvalidationListener reportListener = ignored -> render();
    private long reportId;
    private SpamReport report;
    private boolean unavailable, disposed;
    @FXML private Label caseLabel, statusLabel, reportedUserLabel, reporterLabel, reasonLabel, messageLabel, validationLabel;
    @FXML private TextArea notesArea;
    @FXML private Button backButton, reviewButton, dismissButton, warnButton, suspendButton;

    public WarningDetailController(AdminService service, AdminNavigator navigator) {
        this.service = service; this.navigator = navigator;
        if (!(service instanceof RemoteService)) service.getReports().addListener(reportListener);
    }

    @FXML private void initialize() {
        backButton.setOnAction(event -> navigator.navigate(ViewRequest.of(AdminRoute.MODERATION)));
        reviewButton.setOnAction(event -> confirm(Decision.REVIEW));
        dismissButton.setOnAction(event -> confirm(Decision.DISMISS));
        warnButton.setOnAction(event -> confirm(Decision.WARN));
        suspendButton.setOnAction(event -> confirm(Decision.SUSPEND));
        notesArea.textProperty().addListener((o, old, value) -> updateSuspensionValidation());
    }

    public void present(long id) {
        reportId = id;
        if (!(service instanceof RemoteService)) { render(); return; }
        setActionsDisabled(true);
        ServiceTasks.latest(service, validationLabel, "Loading report…", () -> {
            try { service.loadReport(id); return true; }
            catch (java.io.IOException error) { throw new IllegalStateException(error.getMessage(), error); }
        }, ignored -> { validationLabel.setText(""); render(); });
    }

    public SpamReport report() { return report; }
    public boolean isUnavailable() { return unavailable; }
    public String messageText() {
        if (report == null) return "";
        return service.getMessage(report.getMessageId()).map(message -> message.isReadable() ? message.getContent()
                : "Encrypted message · sender #" + message.getSenderId() + " · " + com.chatsystem.shared.ui.DisplayDates.utcTimestamp(message.getSentAt()))
                .orElse("Reported message is unavailable");
    }

    public ValidationResult<Void> decide(Decision decision, String notes, boolean confirmed) {
        if (!confirmed) return failure("Decision cancelled");
        SpamReport current = service.getReport(reportId).orElse(null);
        if (current == null || current.getStatus() != ReportStatus.PENDING) return failure("Report is no longer pending");
        var result = switch (decision) {
            case REVIEW -> service.reviewReport(reportId, notes);
            case DISMISS -> service.dismissReport(reportId, notes);
            case WARN -> service.warnUser(reportId, notes);
            case SUSPEND -> service.suspendUser(reportId, notes);
        };
        if (!(service instanceof RemoteService)) render();
        return result;
    }

    private void confirm(Decision decision) {
        var dialog = new Alert(Alert.AlertType.CONFIRMATION, decision + " this report?", ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().getStylesheets().add(navigator.stylesheet());
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        String notes = notesArea.getText();
        ServiceTasks.run(service, validationLabel, "Recording decision…", () -> decide(decision, notes, true), 
        result -> {
            if (result.isSuccess()) render(); 
            else {
                present(reportId); // refresh report in case it was resolved by another admin
            }
            validationLabel.setText(result.isSuccess() ? "Decision recorded" : result.errors().get(0).message());
        });
    }

    private void render() {
        if (disposed) return;
        report = service.getReport(reportId).orElse(null);
        if ( report == null || report.getStatus() == ReportStatus.DISMISSED || report.getStatus() == ReportStatus.REVIEWED) unavailable = true;
        else unavailable = false;
        if (caseLabel == null) return;
        setActionsDisabled(unavailable || report.getStatus() != ReportStatus.PENDING);
        if (report == null) {
            statusLabel.setText("Unavailable");
            reasonLabel.setText("Report is unavailable");
            notesArea.clear();
            notesArea.setEditable(false);
            return;
        }
        caseLabel.setText("CASE WR-" + report.getId() + " · MESSAGE " + report.getMessageId());
        statusLabel.setText(report.getStatus().name()); reasonLabel.setText(report.getReason());
        reportedUserLabel.setText(service.getUser(report.getReportedUserId()).map(UserAccount::getDisplayName).orElse(report.getReportedUsername()));
        reporterLabel.setText(service.getUser(report.getReporterId()).map(UserAccount::getDisplayName).orElse("Account #" + report.getReporterId()));
        messageLabel.setText(messageText());
        boolean pending = report.getStatus() == ReportStatus.PENDING;
        notesArea.setEditable(pending);
        if (!pending) {
            String action = report.getAction();
            if (action == null || action.isBlank()) notesArea.setText(report.getReviewNotes());
            else notesArea.setText(action + " · " + report.getReviewNotes());
        }
        updateSuspensionValidation();
    }

    private void updateSuspensionValidation() {
        boolean pending = report != null && report.getStatus() == ReportStatus.PENDING && !unavailable;
        boolean missing = notesArea.getText() == null || notesArea.getText().isBlank();
        suspendButton.setDisable(!pending || missing);
        suspendButton.setOpacity(suspendButton.isDisabled() ? 0.45 : 1.0);
        validationLabel.setText(pending && missing ? "Enter a moderation decision before suspending this account." : "");
        validationLabel.setStyle("-fx-text-fill: #ff7b86;");
    }

    private void setActionsDisabled(boolean disabled) {
        reviewButton.setDisable(disabled); dismissButton.setDisable(disabled); warnButton.setDisable(disabled); suspendButton.setDisable(disabled);
    }

    @Override public void dispose() { disposed = true; service.getReports().removeListener(reportListener); }
    private static ValidationResult<Void> failure(String message) { return ValidationResult.failure(List.of(ValidationError.global(message))); }
}
