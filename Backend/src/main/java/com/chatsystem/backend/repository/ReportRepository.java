package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.MessageInfo;
import com.chatsystem.backend.model.ReportInfo;

public class ReportRepository {
    private static final String REPORT_SELECT = """
            SELECT r.report_id, r.message_id, r.reporter_id, r.reported_user_id,
                   u.username AS reported_username, r.reason, r.status, r.created_at,
                   a.action_type, a.notes
            FROM chat.spam_reports r
            JOIN chat.users u ON u.user_id = r.reported_user_id
            JOIN chat.messages m ON m.message_id = r.message_id
            LEFT JOIN chat.moderation_actions a ON a.report_id = r.report_id
            """;
    private final ConnectionFactory factory;

    public ReportRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    private ReportInfo mapRow(ResultSet result) throws SQLException {
        return new ReportInfo(result.getLong("report_id"), result.getLong("message_id"),
                result.getLong("reporter_id"), result.getLong("reported_user_id"),
                result.getString("reported_username"), result.getString("reason"), result.getString("status"),
                result.getTimestamp("created_at").toInstant(), result.getString("action_type"), result.getString("notes"));
    }

    public ReportInfo submit(long reporterId, long messageId, String reason) throws SQLException {
        try (Connection connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long reportId;
                try (PreparedStatement statement = connection.prepareStatement("SELECT chat.submit_spam_report(?, ?, ?)")) {
                    statement.setLong(1, reporterId);
                    statement.setLong(2, messageId);
                    statement.setString(3, reason);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Report could not be submitted.");
                        reportId = result.getLong(1);
                    }
                }
                ReportInfo report = findById(connection, reportId);
                if (report == null) throw new SQLException("Submitted report could not be loaded.");
                connection.commit();
                return report;
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    public List<ReportInfo> findMine(long reporterId, ReportFilter filter) throws SQLException {
        return findReports(reporterId, filter);
    }

    public List<ReportInfo> findForAdmin(ReportFilter filter) throws SQLException {
        return findReports(null, filter);
    }

    private List<ReportInfo> findReports(Long reporterId, ReportFilter filter) throws SQLException {
        if (filter == null) throw new IllegalArgumentException("Report filter is required.");
        if (filter.page() < 0 || filter.pageSize() <= 0) {
            throw new IllegalArgumentException("Page must be nonnegative and page size must be positive.");
        }
        if (filter.from() != null && filter.until() != null && !filter.from().isBefore(filter.until())) {
            throw new IllegalArgumentException("Report date range must have a start before its end.");
        }
        String status = filter.status();
        if (status != null && !List.of("PENDING", "REVIEWED", "DISMISSED").contains(status)) {
            throw new IllegalArgumentException("Unsupported report status.");
        }
        String sort = filter.sort() == null ? "NEWEST" : filter.sort();
        String order = switch (sort) {
            case "NEWEST" -> "r.created_at DESC, r.report_id DESC";
            case "OLDEST" -> "r.created_at, r.report_id";
            case "USERNAME" -> "lower(u.username), r.report_id";
            default -> throw new IllegalArgumentException("Unsupported report sort.");
        };
        String sql = REPORT_SELECT + """
                WHERE (CAST(? AS bigint) IS NULL OR r.reporter_id = ?)
                    AND (strpos(CAST(r.report_id AS text), ?) > 0
                        OR strpos(lower(r.reason), lower(?)) > 0
                        OR strpos(lower(COALESCE(a.notes, '')), lower(?)) > 0
                        OR strpos(lower(u.username), lower(?)) > 0
                        OR strpos(lower(u.full_name), lower(?)) > 0
                        OR strpos(lower(u.email), lower(?)) > 0)
                    AND strpos(lower(u.username), lower(?)) > 0
                    AND (CAST(? AS chat.report_status) IS NULL OR r.status = CAST(? AS chat.report_status))
                    AND (CAST(? AS timestamptz) IS NULL OR r.created_at >= ?)
                    AND (CAST(? AS timestamptz) IS NULL OR r.created_at < ?)
                    AND (CAST(? AS bigint) IS NULL OR m.conversation_id = ?)
                ORDER BY %s
                LIMIT ? OFFSET ?
                """.formatted(order);
        String query = filter.query() == null ? "" : filter.query().strip();
        Timestamp from = filter.from() == null ? null : Timestamp.from(filter.from());
        Timestamp until = filter.until() == null ? null : Timestamp.from(filter.until());
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, reporterId, java.sql.Types.BIGINT);
            statement.setObject(2, reporterId, java.sql.Types.BIGINT);
            for (int index = 3; index <= 8; index++) statement.setString(index, query);
            statement.setString(9, filter.reportedUsername() == null ? "" : filter.reportedUsername().strip());
            statement.setString(10, status);
            statement.setString(11, status);
            statement.setTimestamp(12, from);
            statement.setTimestamp(13, from);
            statement.setTimestamp(14, until);
            statement.setTimestamp(15, until);
            statement.setObject(16, filter.conversationId(), java.sql.Types.BIGINT);
            statement.setObject(17, filter.conversationId(), java.sql.Types.BIGINT);
            statement.setInt(18, filter.pageSize());
            statement.setLong(19, (long) filter.page() * filter.pageSize());
            try (ResultSet result = statement.executeQuery()) {
                List<ReportInfo> reports = new ArrayList<>();
                while (result.next()) reports.add(mapRow(result));
                return reports;
            }
        }
    }

    public ReportInfo findById(long reportId) throws SQLException {
        try (Connection connection = factory.getConnection()) {
            return findById(connection, reportId);
        }
    }

    private ReportInfo findById(Connection connection, long reportId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(REPORT_SELECT + " WHERE r.report_id = ?")) {
            statement.setLong(1, reportId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? mapRow(result) : null;
            }
        }
    }

    public MessageInfo findEvidence(long adminId, long reportId) throws SQLException {
        String sql = """
                SELECT chat.require_system_admin(?), m.message_id, m.conversation_id, m.sender_id,
                       m.message_seq, m.sent_at,
                       CASE WHEN c.encryption_mode = 'NONE' THEN m.content ELSE NULL END AS content
                FROM chat.spam_reports r
                JOIN chat.messages m ON m.message_id = r.message_id
                JOIN chat.conversations c ON c.conversation_id = m.conversation_id
                WHERE r.report_id = ?
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, adminId);
            statement.setLong(2, reportId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new MessageInfo(result.getLong("message_id"), result.getLong("conversation_id"),
                        result.getLong("sender_id"), result.getLong("message_seq"),
                        result.getString("content"), result.getTimestamp("sent_at").toInstant());
            }
        }
    }

    public ReportInfo moderate(long adminId, long reportId, String action, String notes) throws SQLException {
        if (action == null || !List.of("REVIEW", "DISMISS", "WARN", "SUSPEND").contains(action)) {
            throw new IllegalArgumentException("Unsupported moderation action.");
        }
        try (Connection connection = factory.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT chat.moderate_report(?, ?, CAST(? AS chat.moderation_action_type), ?)")) {
                    statement.setLong(1, adminId);
                    statement.setLong(2, reportId);
                    statement.setString(3, action);
                    statement.setString(4, notes);
                    statement.execute();
                }
                ReportInfo report = findById(connection, reportId);
                if (report == null) throw new SQLException("Moderated report could not be loaded.");
                connection.commit();
                return report;
            } catch (SQLException | RuntimeException failure) {
                rollbackAfterFailure(connection, failure);
                throw failure;
            }
        }
    }

    private void rollbackAfterFailure(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
    }
}
