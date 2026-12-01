package com.chatsystem.shared.remote;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.ConversationType;

final class RemoteData {
    private RemoteData() { }

    static long number(Map<?, ?> data, String key) {
        if (!(data.get(key) instanceof Number number)) throw new IllegalArgumentException("Missing " + key);
        return number.longValue();
    }

    static Instant instant(Map<?, ?> data, String key) {
        return Instant.parse((String) data.get(key));
    }

    static Conversation conversation(Map<?, ?> data) {
        Conversation conversation = new Conversation(number(data, "id"), ConversationType.valueOf((String) data.get("type")),
                number(data, "createdBy"), instant(data, "createdAt"), Objects.toString(data.get("name"), ""),
                Objects.toString(data.get("description"), ""));
        conversation.updatePreview(Objects.toString(data.get("lastMessagePreview"), ""),
                data.get("lastMessageAt") == null ? conversation.getCreatedAt() : instant(data, "lastMessageAt"));
        return conversation;
    }

    static Message message(Map<?, ?> data) {
        return new Message(number(data, "id"), number(data, "conversationId"), number(data, "senderId"),
                number(data, "sequence"), Objects.toString(data.get("content"), "Encrypted message"), instant(data, "sentAt"));
    }

    static void updateUser(UserAccount user, UserAccount incoming) {
        user.updateEmail(incoming.getEmail());
        user.updateProfile(incoming.getDisplayName(), incoming.getUsername(), incoming.getBio());
        user.updatePersonalDetails(incoming.getAddress(), incoming.getDateOfBirth(), incoming.getGender());
        user.setStatus(incoming.getStatus());
        user.setOnline(incoming.isOnline());
    }
}
