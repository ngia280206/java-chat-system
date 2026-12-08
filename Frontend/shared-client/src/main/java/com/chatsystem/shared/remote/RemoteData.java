package com.chatsystem.shared.remote;

import com.chatsystem.shared.crypto.EncryptedPayload;
import java.util.Base64;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.ConversationType;
import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.*;
import com.chatsystem.shared.service.AdminService.*;
import java.time.LocalDate;

final class RemoteData {
    private RemoteData() { }

    static long number(Map<?, ?> data, String key) {
        if (!(data.get(key) instanceof Number number)) throw new IllegalArgumentException("Missing " + key);
        return number.longValue();
    }

    static long optionalNumber(Map<?, ?> data, String key) {
        return data.get(key) == null ? 0 : number(data, key);
    }

    static Instant instant(Map<?, ?> data, String key) {
        return Instant.parse((String) data.get(key));
    }

    static Conversation conversation(Map<?, ?> data) {
        Conversation conversation = new Conversation(number(data, "id"), ConversationType.valueOf((String) data.get("type")),
                number(data, "createdBy"), instant(data, "createdAt"), Objects.toString(data.get("name"), ""),
                Objects.toString(data.get("description"), ""), Objects.toString(data.get("encryptionMode"), "NONE"));
        conversation.updatePreview(Objects.toString(data.get("lastMessagePreview"), ""),
                data.get("lastMessageAt") == null ? conversation.getCreatedAt() : instant(data, "lastMessageAt"));
        if (conversation.getType() == ConversationType.ENTITY) {
            long queueOrder = number(data, "queueOrder");
            conversation.initializeEntity(number(data, "entityId"), number(data, "requesterId"), queueOrder);
            conversation.updateAssignment(optionalNumber(data, "assignedResponderId"),
                    (String) data.get("assignmentStatus"), queueOrder);
        }
        return conversation;
    }

    static Message message(Map<?, ?> data) {
        if (data.get("content") == null || data.get("ciphertext") != null || data.get("keyVersion") != null) {
            EncryptedPayload payload = null;
            try {
                payload = new EncryptedPayload(bytes(data, "ciphertext"), bytes(data, "nonce"),
                        Math.toIntExact(number(data, "keyVersion")));
            } catch (IllegalArgumentException | ArithmeticException invalid) {
                // Show a damaged message without losing the rest of the page.
            }
            return new Message(number(data, "id"), number(data, "conversationId"), number(data, "senderId"),
                    number(data, "sequence"), "Unable to decrypt this message", instant(data, "sentAt"), payload, false);
        }
        return new Message(number(data, "id"), number(data, "conversationId"), number(data, "senderId"),
                number(data, "sequence"), (String) data.get("content"), instant(data, "sentAt"), null, true,
                optionalNumber(data, "onBehalfOfEntityId"));
    }

    static byte[] bytes(Map<?, ?> data, String field) {
        if (!(data.get(field) instanceof String encoded)) throw new IllegalArgumentException("Missing " + field);
        return Base64.getDecoder().decode(encoded);
    }

    static void updateUser(UserAccount user, UserAccount incoming) {
        user.updateEmail(incoming.getEmail());
        user.updateProfile(incoming.getDisplayName(), incoming.getUsername(), incoming.getBio());
        user.updatePersonalDetails(incoming.getAddress(), incoming.getDateOfBirth(), incoming.getGender());
        user.setStatus(incoming.getStatus());
        user.setOnline(incoming.isOnline());
    }

    static SpamReport report(Map<?, ?> data) {
        SpamReport report = new SpamReport(number(data, "id"), number(data, "reporterId"), number(data, "reportedUserId"),
                number(data, "messageId"), (String) data.get("reason"), instant(data, "createdAt"));
        report.synchronize(ReportStatus.valueOf((String) data.get("status")), (String) data.get("notes"),
                (String) data.get("action"), (String) data.get("reportedUsername"));
        return report;
    }

    static LoginEvent login(Map<?, ?> data) {
        return new LoginEvent(number(data, "loginId"), number(data, "userId"), instant(data, "loggedInAt"),
                "Chưa ghi nhận", "Chưa ghi nhận");
    }

    static ConversationMember member(Map<?, ?> data) {
        return new ConversationMember(number(data, "conversationId"), number(data, "userId"),
                GroupRole.valueOf((String) data.get("groupRole")), instant(data, "joinedAt"));
    }

    static ActivityEvent activity(Map<?, ?> data) {
        Long conversation = data.get("conversationId") == null ? null : number(data, "conversationId");
        return new ActivityEvent(number(data, "id"), number(data, "userId"),
                ActivityType.valueOf((String) data.get("type")), conversation, instant(data, "occurredAt"));
    }

    static DashboardMetrics metrics(Map<?, ?> data) {
        return new DashboardMetrics(number(data, "totalUsers"), number(data, "activeUsers"), number(data, "lockedUsers"),
                number(data, "totalGroups"), number(data, "pendingReports"), number(data, "messageCount"),
                number(data, "loginCount"), number(data, "activeUsersInRange"));
    }

    static DailyActivity daily(Map<?, ?> data) {
        return new DailyActivity(LocalDate.parse((String) data.get("date")), number(data, "appOpens"), number(data, "messages"));
    }

    static Map<String, Object> reportFilter(ReportFilter filter) {
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("query", filter.query()); payload.put("reportedUsername", filter.reportedUsername());
        payload.put("status", filter.status()); payload.put("sort", filter.sort()); payload.put("conversationId", filter.conversationId());
        payload.put("from", time(filter.from())); payload.put("until", time(filter.until()));
        payload.put("page", filter.page()); payload.put("pageSize", filter.pageSize());
        return payload;
    }

    static Map<String, Object> statsFilter(StatsFilter filter) {
        Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("query", filter.query()); payload.put("sort", filter.sort()); payload.put("metric", filter.metric());
        payload.put("operator", filter.operator()); payload.put("threshold", filter.threshold());
        payload.put("from", time(filter.from())); payload.put("until", time(filter.until()));
        return payload;
    }

    static String time(Instant value) { return value == null ? null : value.toString(); }
}
