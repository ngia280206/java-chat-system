package com.chatsystem.user.ui.cell;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.ConversationType;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;

public final class ConversationCell extends ListCell<Conversation> {

    private final com.chatsystem.shared.service.ChatService chat;
    public ConversationCell(com.chatsystem.shared.service.ChatService chat) { this.chat = chat; }

    @Override
    protected void updateItem(Conversation item, boolean empty) {
        super.updateItem(item, empty);
        setText(null);
        if (empty || item == null) { setGraphic(null); return; }
        var title = new Label();
        title.getStyleClass().add("list-title");
        var peer = chat.directPeer(item.getId());
        var requester = chat.entityRequester(item.getId());
        if (requester.isPresent()) {
            title.textProperty().bind(Bindings.createStringBinding(() -> chat.titleOf(item),
                    requester.get().displayNameProperty(), item.nameProperty()));
        } else {
            title.textProperty().bind(peer.map(UserAccount::displayNameProperty).orElse(item.nameProperty()));
        }
        var preview = new javafx.scene.control.Label();
        preview.getStyleClass().add("list-preview");
        preview.textProperty().bind(item.lastMessagePreviewProperty());
        var state = new javafx.scene.control.Label();
        state.getStyleClass().add("tiny-muted");
        if (item.getType() == ConversationType.ENTITY) {
            state.setText("Organization");
        } else {
            peer.ifPresentOrElse(user -> state.textProperty().bind(
                    Bindings.when(user.onlineProperty()).then("Online").otherwise("Offline")), () -> state.setText("Group"));
        }
        var unread = new javafx.scene.control.Label();
        unread.getStyleClass().add("tiny-muted");
        unread.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                () -> chat.isUnread(item.getId()) ? "New" : "", chat.unreadCountProperty()));
        var text = new javafx.scene.layout.VBox(4, title, preview, state);
        text.setMinWidth(0);
        title.setMaxWidth(Double.MAX_VALUE);
        preview.setMaxWidth(Double.MAX_VALUE);
        javafx.scene.layout.HBox.setHgrow(text, javafx.scene.layout.Priority.ALWAYS);
        var row = new javafx.scene.layout.HBox(10, CellLayout.avatar(chat.titleOf(item)), text, unread);
        row.prefWidthProperty().bind(javafx.beans.binding.Bindings.max(0, widthProperty().subtract(20)));
        setGraphic(row);
    }
}
