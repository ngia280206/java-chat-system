package com.chatsystem.user.ui.cell;

import com.chatsystem.shared.ui.DisplayDates;

import com.chatsystem.shared.model.Message;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.ZoneId;
import java.util.function.Consumer;
import java.util.function.LongFunction;

public final class MessageBubble extends ListCell<Message> {
    private final LongFunction<String> entityName;
    private final long currentUserId;
    private final LongFunction<String> displayName;
    private final Consumer<Message> hide;
    private final Consumer<Message> ask;
    private final Consumer<Message> report;
    private final LongFunction<com.chatsystem.shared.model.UserAccount> users;

    public MessageBubble() { this(-1, id -> "Member #" + id, null, null); }

    public MessageBubble(long currentUserId, LongFunction<String> displayName,
                         Consumer<Message> hide, Consumer<Message> ask) {
        this(currentUserId, displayName, hide, ask, null);
    }

    public MessageBubble(long currentUserId, LongFunction<String> displayName,
                         Consumer<Message> hide, Consumer<Message> ask, LongFunction<com.chatsystem.shared.model.UserAccount> users) {
        this(currentUserId, displayName, hide, ask, users, null);
    }

    public MessageBubble(long currentUserId, LongFunction<String> displayName,
                         Consumer<Message> hide, Consumer<Message> ask,
                         LongFunction<com.chatsystem.shared.model.UserAccount> users, Consumer<Message> report) {
        this(currentUserId, displayName, hide, ask, users, report, id -> "Organization #" + id);
    }
    public MessageBubble(long currentUserId, LongFunction<String> displayName, Consumer<Message> hide,
                         Consumer<Message> ask, LongFunction<com.chatsystem.shared.model.UserAccount> users,
                         Consumer<Message> report, LongFunction<String> entityName) {
        this.entityName = entityName;
        this.currentUserId = currentUserId;
        this.displayName = displayName;
        this.hide = hide;
        this.ask = ask;
        this.report = report;
        this.users = users;
    }

    @Override protected void updateItem(Message message, boolean empty) {
        super.updateItem(message, empty);
        setText(null);
        getStyleClass().remove("message-bubble");
        if (empty || message == null) { setGraphic(null); setContextMenu(null); return; }

        boolean mine = message.getSenderId() == currentUserId;
        Label sender = new Label(mine ? "You" : displayName.apply(message.getSenderId()));
        if (message.getOnBehalfOfEntityId() != 0) sender.setText(displayName.apply(message.getSenderId()) + " · " + entityName.apply(message.getOnBehalfOfEntityId()));
        if (message.getOnBehalfOfEntityId() == 0 && !mine && users != null) {
            var user = users.apply(message.getSenderId());
            if (user != null) sender.textProperty().bind(user.displayNameProperty());
        }
        sender.getStyleClass().addAll("small-heading", "message-sender");
        sender.setWrapText(true);
        sender.setMinWidth(0);
        sender.setMinHeight(Region.USE_PREF_SIZE);
        Label text = new Label(message.getContent());
        text.getStyleClass().add("message-text"); text.setWrapText(true);
        text.setMinWidth(0);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.setMaxWidth(Double.MAX_VALUE);
        ZoneId zone = ZoneId.systemDefault();
        Label time = new Label(DisplayDates.shortTimestamp(message.getSentAt(), zone));
        time.setTooltip(new Tooltip(DisplayDates.timestamp(message.getSentAt(), zone)));
        time.getStyleClass().add("message-time");
        time.setMinHeight(Region.USE_PREF_SIZE);
        VBox bubble = new VBox(4, sender, text, time);
        bubble.setMinWidth(0);
        bubble.setMinHeight(Region.USE_PREF_SIZE);
        bubble.getStyleClass().add(mine ? "message-mine" : "message-theirs");
        HBox row = new HBox(bubble);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        HBox.setHgrow(bubble, Priority.NEVER);
        row.setMinWidth(0);
        row.setMinHeight(Region.USE_PREF_SIZE);
        row.setMaxWidth(Double.MAX_VALUE);
        // Cell width already excludes the list's scrollbar; also account for its CSS padding.
        row.prefWidthProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> Math.max(0, getWidth() - snappedLeftInset() - snappedRightInset()),
                widthProperty(), insetsProperty()));
        bubble.maxWidthProperty().bind(row.prefWidthProperty().multiply(0.75));
        setGraphic(row); getStyleClass().add("message-bubble");

        if (hide != null) {
            MenuItem hideItem = new MenuItem("Hide Message"); hideItem.setOnAction(event -> hide.accept(message));
            var menu = new ContextMenu(hideItem);
            menu.getStyleClass().add("message-context-menu");
            if (message.isReadable() && message.getPayload() == null && ask != null) {
                MenuItem assistantItem = new MenuItem("Help with my draft");
                assistantItem.setOnAction(event -> ask.accept(message));
                menu.getItems().add(assistantItem);
            }
            if (report != null && !mine) {
                MenuItem reportItem = new MenuItem("Report spam");
                reportItem.setOnAction(event -> report.accept(message));
                menu.getItems().add(reportItem);
            }
            setContextMenu(menu);
        }
    }
}
