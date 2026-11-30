package com.chatsystem.user.ui.cell;

import com.chatsystem.shared.model.Conversation;
import javafx.scene.control.ListCell;

public final class ConversationCell extends ListCell<Conversation> {

    private final com.chatsystem.shared.service.ChatService chat;
    public ConversationCell(com.chatsystem.shared.service.ChatService chat) { this.chat = chat; }

    @Override
    protected void updateItem(Conversation item, boolean empty) {
        super.updateItem(item, empty);
        setText(null);
        setGraphic(empty || item == null ? null : CellLayout.identity(
                chat.titleOf(item), item.getLastMessagePreview()));
    }
}
