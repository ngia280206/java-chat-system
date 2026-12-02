package com.chatsystem.user.ui.cell;

import com.chatsystem.shared.model.UserAccount;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.function.Consumer;

public final class FriendCell extends ListCell<UserAccount> {
    private final Consumer<UserAccount> message, block, remove, createGroup;
    private final Label identity = CellLayout.field("",200,"list-title");
    private final Label username = CellLayout.field("",180,"body-text");
    private final Label presence = CellLayout.field("",110,"pill");
    private final HBox row;
    public FriendCell() { this(ignored->{}, ignored->{}); }
    public FriendCell(Consumer<UserAccount> message, Consumer<UserAccount> block) {
        this(message,block,ignored->{},ignored->{});
    }
    public FriendCell(Consumer<UserAccount> message, Consumer<UserAccount> block,
                      Consumer<UserAccount> remove, Consumer<UserAccount> createGroup) {
        this.message=message;this.block=block;this.remove=remove;this.createGroup=createGroup;
        row = new HBox(12, identity, username, presence,action("Message",this.message),
                action("Create group",this.createGroup),action("Unfriend",this.remove),action("Block",this.block));
        row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
    }
    @Override protected void updateItem(UserAccount user, boolean empty) {
        super.updateItem(user,empty);
        if (empty || user==null) {setText(null);setGraphic(null);return;}
        identity.setText(user.getDisplayName());
        username.setText("@"+user.getUsername());
        presence.setText(user.isOnline()?"Online":"Offline");
        String style = user.isOnline()?"pill-success":"pill";
        if (!presence.getStyleClass().contains(style)) {
            presence.getStyleClass().removeAll("pill", "pill-success");
            presence.getStyleClass().add(style);
        }
        setText(null);setGraphic(row);
    }
    private Button action(String text,Consumer<UserAccount> task) {
        Button button=new Button(text);button.getStyleClass().add("friend-row-action");
        button.setOnAction(e->{
            UserAccount user = getItem();
            if (user != null && !isEmpty()) task.accept(user);
        });return button;
    }
}
