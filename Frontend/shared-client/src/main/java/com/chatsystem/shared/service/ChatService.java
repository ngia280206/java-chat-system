package com.chatsystem.shared.service;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.validation.ValidationResult;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.collections.ObservableList;
import java.util.List;
import java.util.Optional;

/** Current active account's live, read-only conversations and visible messages. */
public interface ChatService {
    ObservableList<Conversation> getConversations();
    ObservableList<Message> getMessages(long conversationId);
    Conversation getSelectedConversation();
    ReadOnlyObjectProperty<Conversation> selectedConversationProperty();
    int getUnreadCount();
    ReadOnlyIntegerProperty unreadCountProperty();
    java.util.Optional<com.chatsystem.shared.model.UserAccount> directPeer(long conversationId);
    /** Requester shown in the organization's inbox for an accessible conversation. */
    default Optional<UserAccount> entityRequester(long conversationId) { return Optional.empty(); }
    default String titleOf(Conversation conversation) {
        if (conversation.getEntityId() != 0) {
            return entityRequester(conversation.getId())
                    .map(requester -> requester.getDisplayName() + " · " + conversation.getName())
                    .orElse(conversation.getName());
        }
        return conversation.getName().isBlank()
                ? directPeer(conversation.getId()).map(com.chatsystem.shared.model.UserAccount::getDisplayName)
                        .orElse("Direct conversation")
                : conversation.getName();
    }
    boolean isUnread(long conversationId);
    ValidationResult<Void> selectConversation(long conversationId);
    ValidationResult<Conversation> startConversation(long recipientId);
    ValidationResult<Message> sendMessage(long conversationId, String content);
    /** Case-insensitive visible-content search in sequence order; blank matches all visible messages. */
    List<Message> searchMessages(long conversationId, String query);
    ValidationResult<Void> hideMessage(long messageId);
    ValidationResult<Void> hideMessages(long conversationId, List<Long> ids);
    ValidationResult<Void> clearHistory(long conversationId);
    default ValidationResult<Void> loadOlderMessages(long conversationId) { return ValidationResult.success(null); }
    default void clearSelection() { }
}
