package com.chatsystem.backend.service;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.model.*;
import com.chatsystem.backend.repository.*;

public class ReportService {
    private final ReportRepository reports;
    private final MessageRepository messages;
    private final SessionService sessions;
    private final EntityService entities;

    public ReportService(ReportRepository reports, MessageRepository messages, SessionService sessions) {
        this(reports, messages, sessions, null);
    }

    public ReportService(ReportRepository reports, MessageRepository messages, SessionService sessions, EntityService entities) {
        this.reports = reports;
        this.messages = messages;
        this.sessions = sessions;
        this.entities = entities;
    }

    public ReportInfo submit(String token, long messageId, String reason) throws SQLException {
        UserAccount user = requireUser(token);
        requireId(messageId);
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Report reason is required.");
        if (!messages.isVisible(user.getId(), messageId)) throw new SQLException("Message is not visible to this account.", "42501");
        // The SQL trigger checks visibility again while locking the conversation.
        return reports.submit(user.getId(), messageId, reason.strip());
    }

    public List<ReportInfo> mine(String token, ReportFilter filter) throws SQLException {
        return reports.findMine(requireUser(token).getId(), filter);
    }

    public ReportInfo getMine(String token, long reportId) throws SQLException {
        UserAccount user = requireUser(token);
        ReportInfo report = requireReport(reportId);
        if (report.getReporterId() != user.getId()) throw new SQLException("Report belongs to another account.", "42501");
        return report;
    }

    public List<ReportInfo> search(String token, ReportFilter filter) throws SQLException {
        requireAdmin(token);
        return reports.findForAdmin(filter);
    }

    public Map<String, Object> getReport(String token, long reportId) throws SQLException {
        UserAccount admin = requireAdmin(token);
        ReportInfo report = requireReport(reportId);
        MessageInfo evidence = reports.findEvidence(admin.getId(), reportId);
        if (evidence == null) throw new SQLException("Report evidence is unavailable.", "02000");
        return Map.of("report", report.toMap(), "message", evidence.toMap());
    }

    public ReportInfo moderate(String token, long reportId, String action, String notes) throws SQLException {
        UserAccount admin = requireAdmin(token);
        ReportInfo existing = requireReport(reportId);
        if (!"PENDING".equals(existing.getStatus())) throw new SQLException("Report is already resolved.", "23505");
        if (notes == null || notes.isBlank()) throw new IllegalArgumentException("Moderation notes are required.");
        ReportInfo result = reports.moderate(admin.getId(), reportId, action, notes.strip());
        if ("SUSPEND".equals(action)) {
            sessions.invalidateUserSessions(result.getReportedUserId());
            if (entities != null) entities.onAccountUnavailable(result.getReportedUserId());
        }
        return result;
    }

    private ReportInfo requireReport(long reportId) throws SQLException {
        requireId(reportId);
        ReportInfo report = reports.findById(reportId);
        if (report == null) throw new SQLException("Report does not exist.", "02000");
        return report;
    }

    private UserAccount requireUser(String token) throws SQLException {
        UserAccount user = sessions.requireUser(token);
        if (user == null) throw new SecurityException("Invalid or expired session token.");
        return user;
    }

    private UserAccount requireAdmin(String token) throws SQLException {
        UserAccount admin = sessions.requireAdmin(token);
        if (admin != null) return admin;
        requireUser(token);
        throw new SQLException("System administrator permission is required.", "42501");
    }

    private void requireId(long id) {
        if (id <= 0) throw new IllegalArgumentException("Choose a positive ID.");
    }
}
