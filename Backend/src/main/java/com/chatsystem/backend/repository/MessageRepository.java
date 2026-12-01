package com.chatsystem.backend.repository;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.MessageInfo;

/*
public MessageRepository(ConnectionFactory factory)	Nhận kết nối DB.
public MessageInfo send(long actorId, long conversationId, String content) throws SQLException	Gọi chat.send_text_message rồi đọc tin vừa lưu trong cùng transaction.
public List<MessageInfo> findHistory(long actorId, long conversationId, int limit, Long beforeSequence) throws SQLException	Gọi chat.get_visible_messages, lấy trang cũ hơn beforeSequence.
public List<MessageInfo> findAfter(long actorId, long conversationId, long afterSequence, int limit) throws SQLException	Tin nhìn thấy sau sequence, sắp tăng dần để polling không bỏ sót.
public List<MessageInfo> search(long actorId, long conversationId, String query, int limit) throws SQLException	Dùng chat.search_visible_messages khi nối thao tác tìm tin đang có trong interface.
public void hide(long actorId, long messageId) throws SQLException	Dùng chat.hide_message cho thao tác ẩn đang có trong interface.
public long clear(long actorId, long conversationId) throws SQLException	Dùng chat.clear_history, trả watermark hiện tại.
 */
/*
Mỗi repository cần private mapRow tương ứng nếu đọc ResultSet trực tiếp, trả UserInfo/FriendRequestInfo/ConversationInfo/MessageInfo và throws SQLException. Dùng try-with-resources để đóng Connection, PreparedStatement và ResultSet. Transaction có rollback khi một bước thất bại, kết quả trả thành công sau COMMIT. */

public class MessageRepository {
    private ConnectionFactory factory;

    public MessageRepository(ConnectionFactory factory) {
        this.factory = factory;
    }
    private MessageInfo mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new MessageInfo(
                rs.getLong("message_id"),
                rs.getLong("conversation_id"),
                rs.getLong("sender_id"),
                rs.getLong("message_seq"),
                rs.getString("content"),
                rs.getTimestamp("sent_at").toInstant()
        );
    }
    public MessageInfo send(long actorId, long conversationId, String content) throws SQLException {
        try (var conn = factory.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long messageId;
                try (var stmt = conn.prepareStatement("SELECT chat.send_text_message(?, ?, ?)")) {
                    stmt.setLong(1, actorId);
                    stmt.setLong(2, conversationId);
                    stmt.setString(3, content);
                    try (var rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Failed to send message");
                        }
                        messageId = rs.getLong(1);
                    }
                }

                MessageInfo message;
                try (var stmt = conn.prepareStatement("SELECT * FROM chat.messages WHERE message_id = ?")) {
                    stmt.setLong(1, messageId);
                    try (var rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Sent message could not be loaded");
                        }
                        message = mapRow(rs);
                    }
                }
                conn.commit();
                return message;
            } catch (SQLException | RuntimeException failure) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }
    public List<MessageInfo> findHistory(long actorId, long conversationId, int limit, Long beforeSequence) throws SQLException {
        try (var conn = factory.getConnection()) {
            try (var stmt = conn.prepareStatement("SELECT * FROM chat.get_visible_messages(?, ?, ?, ?)")) {
                stmt.setLong(1, actorId);
                stmt.setLong(2, conversationId);
                stmt.setInt(3, limit);
                if (beforeSequence != null) {
                    stmt.setLong(4, beforeSequence);
                } else {
                    stmt.setNull(4, java.sql.Types.BIGINT);
                }
                try (var rs = stmt.executeQuery()) {
                    List<MessageInfo> messages = new ArrayList<>();
                    while (rs.next()) {
                        messages.add(mapRow(rs));
                    }
                    return messages;
                }
            }
        }
    }
    public List<MessageInfo> findAfter(long actorId, long conversationId, long afterSequence, int limit) throws SQLException {
        if (limit < 1 || limit > 200) {
            throw new SQLException("Page size must be between 1 and 200");
        }
        if (afterSequence < 0) {
            throw new SQLException("Message sequence cannot be negative");
        }
        String sql = """
                SELECT m.*
                FROM chat.messages m
                JOIN chat.conversation_members cm ON cm.conversation_id = m.conversation_id
                JOIN chat.users actor ON actor.user_id = cm.user_id
                WHERE cm.user_id = ? AND m.conversation_id = ?
                    AND cm.left_at IS NULL AND actor.status = 'ACTIVE'
                    AND m.message_seq > ?
                    AND m.message_seq > cm.history_cleared_through_seq
                    AND NOT EXISTS (
                        SELECT 1 FROM chat.message_hidden_for_users h
                        WHERE h.user_id = cm.user_id AND h.message_id = m.message_id
                    )
                ORDER BY m.message_seq ASC
                LIMIT ?
                """;
        try (var conn = factory.getConnection()) {
            try (var stmt = conn.prepareStatement(sql)) {
                stmt.setLong(1, actorId);
                stmt.setLong(2, conversationId);
                stmt.setLong(3, afterSequence);
                stmt.setInt(4, limit);
                try (var rs = stmt.executeQuery()) {
                    List<MessageInfo> messages = new ArrayList<>();
                    while (rs.next()) {
                        messages.add(mapRow(rs));
                    }
                    return messages;
                }
            }
        }
    }
    public List<MessageInfo> search(long actorId, long conversationId, String query, int limit) throws SQLException {
        try (var conn = factory.getConnection()) {
            try (var stmt = conn.prepareStatement("SELECT * FROM chat.search_visible_messages(?, ?, ?, ?)")) {
                stmt.setLong(1, actorId);
                stmt.setLong(2, conversationId);
                stmt.setString(3, query);
                stmt.setInt(4, limit);
                try (var rs = stmt.executeQuery()) {
                    List<MessageInfo> messages = new ArrayList<>();
                    while (rs.next()) {
                        messages.add(mapRow(rs));
                    }
                    return messages;
                }
            }
        }
    }
    public void hide(long actorId, long messageId) throws SQLException {
        try (var conn = factory.getConnection()) {
            try (var stmt = conn.prepareStatement("SELECT chat.hide_message(?, ?)")) {
                stmt.setLong(1, actorId);
                stmt.setLong(2, messageId);
                stmt.executeQuery();
            }
        }
    }
    public long clear(long actorId, long conversationId) throws SQLException {
        try (var conn = factory.getConnection()) {
            try (var stmt = conn.prepareStatement("SELECT chat.clear_history(?, ?)")) {
                stmt.setLong(1, actorId);
                stmt.setLong(2, conversationId);
                try (var rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong(1);
                    } else {
                        throw new SQLException("Failed to clear history");
                    }
                }
            }
        }
    }
}
