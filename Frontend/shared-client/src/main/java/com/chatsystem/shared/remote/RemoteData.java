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
                Objects.toString(data.get("description"), ""), Objects.toString(data.get("encryptionMode"), "NONE"));
        conversation.updatePreview(Objects.toString(data.get("lastMessagePreview"), ""),
                data.get("lastMessageAt") == null ? conversation.getCreatedAt() : instant(data, "lastMessageAt"));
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
                number(data, "sequence"), (String) data.get("content"), instant(data, "sentAt"));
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
}
