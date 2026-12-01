package com.chatsystem.user.controller.chat;

import com.chatsystem.shared.service.AdminService;
import com.chatsystem.shared.service.ChatService;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.user.navigation.*;
import javafx.fxml.FXML;

public final class ChatGroupController extends ChatConversationController {
    private final AdminService directory;
    private final com.chatsystem.shared.service.SocialService social;
    private final com.chatsystem.shared.service.GroupService groups;
    @FXML private javafx.scene.control.ListView<com.chatsystem.shared.model.ConversationMember> chatMemberList;
    @FXML private javafx.scene.control.Label memberFeedbackLabel;
    public ChatGroupController(ChatService chat, UserSession session, AdminService directory, UserNavigator navigator) {
        super(chat, session, directory, navigator);
        this.directory=directory;
        this.social = null;
        this.groups = null;
    }
    public ChatGroupController(ChatService chat, UserSession session, com.chatsystem.shared.service.SocialService social,
                               com.chatsystem.shared.service.GroupService groups, UserNavigator navigator) {
        super(chat, session, social, navigator);
        this.directory = null; this.social = social; this.groups = groups;
    }
    @Override public void present(long id) {
        super.present(id);
        chatMemberList.setItems(groups == null ? javafx.collections.FXCollections.observableArrayList(directory.getGroupMembers(id)) : groups.getMembers(id));
        chatMemberList.setCellFactory(ignored -> new javafx.scene.control.ListCell<>() {
            @Override protected void updateItem(com.chatsystem.shared.model.ConversationMember member,boolean empty) {
                super.updateItem(member,empty);setText(null);
                if(empty||member==null){setGraphic(null);return;}
                var user=(social == null ? directory.getUser(member.getUserId()) : social.findUser(member.getUserId())).orElse(null);
                var name=new javafx.scene.control.Label(user==null?"Unknown user":user.getDisplayName());name.getStyleClass().add("list-title");
                var role=new javafx.scene.control.Label(member.getRole().name());role.getStyleClass().add("tiny-muted");
                setGraphic(new javafx.scene.layout.VBox(5,name,role));
            }
        });
        if (groups != null) {
            com.chatsystem.user.ui.ServiceTasks.run(groups, memberFeedbackLabel, "Loading group members…", () -> {
                try { groups.refreshMembers(id); return true; }
                catch (java.io.IOException e) { throw new IllegalStateException(e); }
            }, ignored -> { chatMemberList.refresh(); memberFeedbackLabel.setText(""); });
        }
    }
    @FXML private void groupDetails() {
        navigator.navigate(ViewRequest.conversation(UserRoute.GROUP_DETAILS, conversationId()));
    }
}
