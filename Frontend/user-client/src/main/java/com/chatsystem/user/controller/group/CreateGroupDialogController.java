package com.chatsystem.user.controller.group;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.service.*;
import com.chatsystem.user.navigation.*;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.*;
import java.util.stream.Collectors;

public final class CreateGroupDialogController {
    private final GroupService groups;private final UserNavigator nav;
    private final SocialService social;
    private final Map<Long, UserAccount> chosenMembers = new LinkedHashMap<>();
    private boolean filtering;
    @FXML private TextField groupNameField,memberSearchField;
    @FXML private TextArea descriptionField;
    @FXML private ListView<UserAccount> memberList;
    @FXML private Label feedbackLabel,chosenMembersLabel;
    public CreateGroupDialogController(GroupService g,UserNavigator n){this(g,null,n);}
    public CreateGroupDialogController(GroupService g,SocialService s,UserNavigator n){groups=g;social=s;nav=n;}
    @FXML private void initialize(){
        if(social==null)return;
        FilteredList<UserAccount> people=new FilteredList<>(social.getDiscoverableUsers());
        memberList.setItems(people);
        memberList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        memberList.setCellFactory(x->new ListCell<>(){
            @Override protected void updateItem(UserAccount user,boolean empty){super.updateItem(user,empty);
                setText(empty||user==null?null:user.getDisplayName()+" (@"+user.getUsername()+")");}
        });
        memberList.setPlaceholder(new Label("No accounts found"));
        memberSearchField.textProperty().addListener((o,a,q)-> {
            filtering = true;
            try {
                String needle=q.strip().toLowerCase(Locale.ROOT).replaceFirst("^@","");
                people.setPredicate(u -> u.getDisplayName().toLowerCase(Locale.ROOT).contains(needle)
                        || u.getUsername().toLowerCase(Locale.ROOT).contains(needle));
                memberList.getSelectionModel().clearSelection();
                for (UserAccount selected : chosenMembers.values()) if (people.contains(selected)) memberList.getSelectionModel().select(selected);
            } finally { filtering = false; }
            updateSelection();
        });
        memberList.getSelectionModel().getSelectedItems().addListener(
            (javafx.collections.ListChangeListener<UserAccount>)change -> {
                if (filtering) return;
                while (change.next()) {
                    for (UserAccount removed : change.getRemoved()) chosenMembers.remove(removed.getId());
                    for (UserAccount added : change.getAddedSubList()) chosenMembers.put(added.getId(), added);
                }
                updateSelection();
            });
    }
    /** Preselect a friend or search result when launched from its contextual action. */
    public void presetMember(UserAccount user){
        if(user==null||memberList==null)return;
        chosenMembers.put(user.getId(), user);
        memberList.getSelectionModel().select(user);updateSelection();
    }
    private void updateSelection(){
        if(chosenMembersLabel==null)return;
        var selected=chosenMembers.values();
        chosenMembersLabel.setText(selected.isEmpty()?"No members selected":"Selected: "+selected.stream()
                .map(u->"@"+u.getUsername()).collect(Collectors.joining(", ")));
    }
    @FXML private void submit(){
        var chosen=List.copyOf(chosenMembers.values());
        if(chosen.isEmpty()){feedbackLabel.setText("Select at least one initial member");return;}
        String name = groupNameField.getText();
        String description = descriptionField.getText();
        var memberIds = chosen.stream().map(UserAccount::getId).toList();
        com.chatsystem.user.ui.ServiceTasks.run(groups, feedbackLabel, "Creating group…",
                () -> groups.createGroup(name, description, memberIds), result -> {
                    if(!result.isSuccess()){feedbackLabel.setText(result.errors().get(0).message());return;}
                    var group = result.value().orElseThrow();
                    groupNameField.getScene().getWindow().hide();
                    nav.navigate(ViewRequest.conversation(UserRoute.CHAT_GROUP, group.getId()));
                });
    }
    @FXML private void cancel(){groupNameField.getScene().getWindow().hide();}
}
