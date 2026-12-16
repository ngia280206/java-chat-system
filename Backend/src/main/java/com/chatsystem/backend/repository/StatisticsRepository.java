package com.chatsystem.backend.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.AdminStats.ActivityRow;
import com.chatsystem.backend.model.AdminStats.FriendRow;
import com.chatsystem.backend.model.AdminStats.MonthRow;
import com.chatsystem.backend.model.UserInfo;

public class StatisticsRepository {
    private static final String BOUNDS = """
            WITH bounds AS (
                SELECT CAST(? AS timestamptz) AS from_at, CAST(? AS timestamptz) AS until_at
            )
            """;
    private static final String USER_COLUMNS = """
            u.user_id, u.username, u.email, u.full_name, u.address, u.date_of_birth,
            u.gender, u.system_role, u.status, u.created_at, u.deleted_at
            """;
    private final ConnectionFactory factory;

    public StatisticsRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    private UserInfo mapRow(ResultSet result) throws SQLException {
        var deletedAt = result.getTimestamp("deleted_at");
        return new UserInfo(result.getLong("user_id"), result.getString("username"), result.getString("email"),
                result.getString("full_name"), result.getString("address"),
                result.getObject("date_of_birth", LocalDate.class), result.getString("gender"),
                result.getString("system_role"), result.getString("status"),
                result.getTimestamp("created_at").toInstant(), deletedAt == null ? null : deletedAt.toInstant());
    }

    public List<UserInfo> findRegistrations(StatsFilter filter) throws SQLException {
        validateFilter(filter);
        String sql = BOUNDS + """
                SELECT %s
                FROM chat.users u CROSS JOIN bounds b
                WHERE (strpos(lower(u.full_name), lower(?)) > 0 OR strpos(lower(u.email), lower(?)) > 0)                     
                    AND (b.from_at IS NULL OR u.created_at >= b.from_at)
                    AND (b.until_at IS NULL OR u.created_at < b.until_at)
                ORDER BY %s
                """.formatted(USER_COLUMNS, userOrder(filter.sort()));
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindRange(statement, filter.from(), filter.until());
            statement.setString(3, query(filter));
            statement.setString(4, query(filter));
            try (ResultSet result = statement.executeQuery()) {
                List<UserInfo> users = new ArrayList<>();
                while (result.next()) users.add(mapRow(result));
                return users;
            }
        }
    }

    public List<FriendRow> findFriendCounts(StatsFilter filter) throws SQLException {
        validateFilter(filter);
        if (filter.metric() != null && !"direct".equals(filter.metric())) {
            throw new IllegalArgumentException("Friend count filtering uses the direct metric.");
        }
        String sql = """
                WITH edges AS (
                    SELECT user_id_1 AS source, user_id_2 AS target FROM chat.friendships
                    UNION ALL
                    SELECT user_id_2 AS source, user_id_1 AS target FROM chat.friendships
                ), reachable AS (
                    SELECT source, target FROM edges
                    UNION
                    SELECT e.source, f.target FROM edges e JOIN edges f ON f.source = e.target
                    WHERE e.source <> f.target
                ), direct_counts AS (
                    SELECT source, count(*) AS direct FROM edges GROUP BY source
                ), extended_counts AS (
                    SELECT source, count(*) AS extended FROM reachable GROUP BY source
                )
                SELECT %s, COALESCE(d.direct, 0) AS direct, COALESCE(e.extended, 0) AS extended
                FROM chat.users u
                LEFT JOIN direct_counts d ON d.source = u.user_id
                LEFT JOIN extended_counts e ON e.source = u.user_id
                WHERE strpos(lower(u.full_name), lower(?)) > 0
                    AND (CAST(? AS bigint) IS NULL OR COALESCE(d.direct, 0) %s ?)
                ORDER BY %s
                """.formatted(USER_COLUMNS, comparison(filter), userOrder(filter.sort()));
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, query(filter));
            statement.setObject(2, filter.threshold(), java.sql.Types.BIGINT);
            statement.setObject(3, filter.threshold(), java.sql.Types.BIGINT);
            try (ResultSet result = statement.executeQuery()) {
                List<FriendRow> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(new FriendRow(mapRow(result), result.getLong("direct"), result.getLong("extended")));
                }
                return rows;
            }
        }
    }

    public List<ActivityRow> findActivity(StatsFilter filter) throws SQLException {
        validateFilter(filter);
        String metric = filter.metric() == null ? "opens" : filter.metric();
        String column = switch (metric) {
            case "opens" -> "COALESCE(o.opens, 0)";
            case "people" -> "COALESCE(m.people, 0)";
            case "groups" -> "COALESCE(m.groups, 0)";
            default -> throw new IllegalArgumentException("Unsupported activity metric.");
        };
        String sql = BOUNDS + """
                , opening_counts AS (
                    SELECT a.user_id, count(*) AS opens
                    FROM chat.activity_logs a CROSS JOIN bounds b
                    WHERE a.event_type = 'APP_OPEN'
                        AND (b.from_at IS NULL OR a.occurred_at >= b.from_at)
                        AND (b.until_at IS NULL OR a.occurred_at < b.until_at)
                    GROUP BY a.user_id
                ), message_counts AS (
                    SELECT m.sender_id,
                           count(DISTINCT peer.user_id) FILTER (WHERE c.type = 'DIRECT') AS people,
                           count(DISTINCT m.conversation_id) FILTER (WHERE c.type = 'GROUP') AS groups
                    FROM chat.messages m
                    JOIN chat.conversations c ON c.conversation_id = m.conversation_id
                    LEFT JOIN chat.conversation_members peer ON c.type = 'DIRECT'
                        AND peer.conversation_id = m.conversation_id AND peer.user_id <> m.sender_id
                    CROSS JOIN bounds b
                    WHERE (b.from_at IS NULL OR m.sent_at >= b.from_at)
                        AND (b.until_at IS NULL OR m.sent_at < b.until_at)
                    GROUP BY m.sender_id
                )
                SELECT %s, COALESCE(o.opens, 0) AS opens,
                       COALESCE(m.people, 0) AS people, COALESCE(m.groups, 0) AS groups
                FROM chat.users u
                LEFT JOIN opening_counts o ON o.user_id = u.user_id
                LEFT JOIN message_counts m ON m.sender_id = u.user_id
                WHERE strpos(lower(u.full_name), lower(?)) > 0
                    AND (COALESCE(o.opens, 0) > 0 OR COALESCE(m.people, 0) > 0 OR COALESCE(m.groups, 0) > 0)
                    AND (CAST(? AS bigint) IS NULL OR %s %s ?)
                ORDER BY %s
                """.formatted(USER_COLUMNS, column, comparison(filter), userOrder(filter.sort()));
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindRange(statement, filter.from(), filter.until());
            statement.setString(3, query(filter));
            statement.setObject(4, filter.threshold(), java.sql.Types.BIGINT);
            statement.setObject(5, filter.threshold(), java.sql.Types.BIGINT);
            try (ResultSet result = statement.executeQuery()) {
                List<ActivityRow> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(new ActivityRow(mapRow(result), result.getLong("opens"),
                            result.getLong("people"), result.getLong("groups")));
                }
                return rows;
            }
        }
    }

    public List<MonthRow> findMonths(int year) throws SQLException {
        if (year < 1 || year > 9999) throw new IllegalArgumentException("Year must be between 1 and 9999.");
        String sql = """
                WITH months AS (
                    SELECT month, make_date(?, month, 1) AS starts_on
                    FROM generate_series(1, 12) AS calendar(month)
                )
                SELECT month,
                       (SELECT count(*) FROM chat.users u
                        WHERE u.created_at >= (starts_on::timestamp AT TIME ZONE 'UTC')
                            AND u.created_at < ((starts_on + interval '1 month') AT TIME ZONE 'UTC')) AS registrations,
                       (SELECT count(DISTINCT a.user_id) FROM chat.activity_logs a
                        WHERE a.event_type = 'APP_OPEN'
                            AND a.occurred_at >= (starts_on::timestamp AT TIME ZONE 'UTC')
                            AND a.occurred_at < ((starts_on + interval '1 month') AT TIME ZONE 'UTC')) AS opening_users
                FROM months ORDER BY month
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, year);
            try (ResultSet result = statement.executeQuery()) {
                List<MonthRow> rows = new ArrayList<>();
                while (result.next()) {
                    rows.add(new MonthRow(result.getInt("month"), result.getLong("registrations"),
                            result.getLong("opening_users")));
                }
                return rows;
            }
        }
    }

    public Map<String, Object> getDashboard(Instant from, Instant until) throws SQLException {
        validateRange(from, until);
        // One statement keeps totals and trend on the same PostgreSQL snapshot.
        String sql = BOUNDS + """
                , scoped_activity AS (
                    SELECT a.* FROM chat.activity_logs a CROSS JOIN bounds b
                    WHERE (b.from_at IS NULL OR a.occurred_at >= b.from_at)
                        AND (b.until_at IS NULL OR a.occurred_at < b.until_at)
                ), metrics AS (
                    SELECT (SELECT count(*) FROM chat.users) AS total_users,
                           (SELECT count(*) FROM chat.users WHERE status = 'ACTIVE') AS active_users,
                           (SELECT count(*) FROM chat.users WHERE status = 'LOCKED') AS locked_users,
                           (SELECT count(*) FROM chat.conversations WHERE type = 'GROUP') AS total_groups,
                           (SELECT count(*) FROM chat.spam_reports WHERE status = 'PENDING') AS pending_reports,
                           (SELECT count(*) FROM chat.messages m
                            WHERE (b.from_at IS NULL OR m.sent_at >= b.from_at)
                                AND (b.until_at IS NULL OR m.sent_at < b.until_at)) AS message_count,
                           (SELECT count(*) FROM chat.login_history l
                            WHERE (b.from_at IS NULL OR l.logged_in_at >= b.from_at)
                                AND (b.until_at IS NULL OR l.logged_in_at < b.until_at)) AS login_count,
                           (SELECT count(DISTINCT user_id) FROM scoped_activity) AS active_users_in_range
                    FROM bounds b
                ), daily AS (
                    SELECT d.activity_date_utc AS date, d.app_open_count AS app_opens, d.message_count AS messages
                    FROM chat.v_daily_activity d CROSS JOIN bounds b
                    WHERE (b.from_at IS NULL OR (d.activity_date_utc::timestamp AT TIME ZONE 'UTC') >= b.from_at)
                        AND (b.until_at IS NULL
                            OR ((d.activity_date_utc + 1)::timestamp AT TIME ZONE 'UTC') <= b.until_at)
                    UNION ALL
                    SELECT (a.occurred_at AT TIME ZONE 'UTC')::date AS date,
                           count(*) FILTER (WHERE a.event_type = 'APP_OPEN') AS app_opens,
                           count(*) FILTER (WHERE a.event_type = 'MESSAGE_SENT') AS messages
                    FROM scoped_activity a CROSS JOIN bounds b
                    WHERE (b.from_at IS NOT NULL
                            AND (date_trunc('day', a.occurred_at AT TIME ZONE 'UTC') AT TIME ZONE 'UTC') < b.from_at)
                        OR (b.until_at IS NOT NULL
                            AND ((date_trunc('day', a.occurred_at AT TIME ZONE 'UTC') + interval '1 day')
                                AT TIME ZONE 'UTC') > b.until_at)
                    GROUP BY (a.occurred_at AT TIME ZONE 'UTC')::date
                )
                SELECT m.*, d.date, d.app_opens, d.messages
                FROM metrics m LEFT JOIN daily d ON true
                ORDER BY d.date
                """;
        try (Connection connection = factory.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindRange(statement, from, until);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Dashboard could not be loaded.");
                Map<String, Object> metrics = new HashMap<>();
                metrics.put("totalUsers", result.getLong("total_users"));
                metrics.put("activeUsers", result.getLong("active_users"));
                metrics.put("lockedUsers", result.getLong("locked_users"));
                metrics.put("totalGroups", result.getLong("total_groups"));
                metrics.put("pendingReports", result.getLong("pending_reports"));
                metrics.put("messageCount", result.getLong("message_count"));
                metrics.put("loginCount", result.getLong("login_count"));
                metrics.put("activeUsersInRange", result.getLong("active_users_in_range"));
                List<Map<String, Object>> trend = new ArrayList<>();
                do {
                    LocalDate date = result.getObject("date", LocalDate.class);
                    if (date != null) {
                        trend.add(Map.of("date", date, "appOpens", result.getLong("app_opens"),
                                "messages", result.getLong("messages")));
                    }
                } while (result.next());
                return Map.of("metrics", metrics, "trend", trend);
            }
        }
    }

    private void validateFilter(StatsFilter filter) {
        if (filter == null) throw new IllegalArgumentException("Statistics filter is required.");
        validateRange(filter.from(), filter.until());
    }

    private void validateRange(Instant from, Instant until) {
        if (from != null && until != null && !from.isBefore(until)) {
            throw new IllegalArgumentException("Statistics date range must have a start before its end.");
        }
    }

    private String query(StatsFilter filter) {
        return filter.query() == null ? "" : filter.query().strip();
    }

    private String userOrder(String sort) {
        return switch (sort == null ? "NAME" : sort) {
            case "NAME" -> "lower(u.full_name), u.user_id";
            case "NEWEST" -> "u.created_at DESC, u.user_id";
            case "OLDEST" -> "u.created_at, u.user_id";
            default -> throw new IllegalArgumentException("Unsupported statistics sort.");
        };
    }

    private String comparison(StatsFilter filter) {
        if (filter.threshold() == null) return "=";
        if (filter.operator() == null) throw new IllegalArgumentException("A comparison operator is required.");
        return switch (filter.operator()) {
            case "=" -> "=";
            case "<" -> "<";
            case ">" -> ">";
            default -> throw new IllegalArgumentException("Unsupported statistics comparison.");
        };
    }

    private void bindRange(PreparedStatement statement, Instant from, Instant until) throws SQLException {
        statement.setTimestamp(1, from == null ? null : Timestamp.from(from));
        statement.setTimestamp(2, until == null ? null : Timestamp.from(until));
    }
}
