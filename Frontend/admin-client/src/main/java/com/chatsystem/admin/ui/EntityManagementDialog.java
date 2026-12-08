package com.chatsystem.admin.ui;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.shared.remote.RemoteEntityService;
import com.chatsystem.shared.service.EntityService;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.beans.InvalidationListener;
import javafx.collections.*;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import javafx.util.StringConverter;
import java.util.Locale;

/** Entity editor follows account forms and member-selection patterns; mutations stay in EntityService. */
public final class EntityManagementDialog {
    private EntityManagementDialog() { }
    public static void show(EntityService service, Window owner, String stylesheet) {
        if (!service.isAvailable()) return;
        boolean remote = service instanceof RemoteEntityService;
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(owner); dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(remote ? "Organizational entities" : "Organizational entities · Frontend demo");
        dialog.getDialogPane().getStylesheets().add(stylesheet);
        dialog.getDialogPane().getButtonTypes().setAll(ButtonType.CLOSE);
        ListView<OrganizationalEntity> entities = new ListView<>(); entities.setId("entityDirectory"); entities.setPrefSize(230, 500);
        TextField entitySearch = new TextField(); entitySearch.setPromptText("Search organizations");
        TextField name = new TextField(), identifier = new TextField(), avatar = new TextField();
        name.setId("entityNameField"); identifier.setId("entityIdentifierField");
        avatar.setPromptText(remote ? "Optional image URL" : "Optional local image");
        TextArea description = new TextArea(); description.setPrefRowCount(2); description.setWrapText(true);
        CheckBox enabled = new CheckBox("Enabled"); enabled.setSelected(true);
        Label feedback = new Label(); feedback.setWrapText(true);
        ListView<EntityResponder> members = new ListView<>(); members.setId("responderList"); members.setPrefHeight(130);
        members.setCellFactory(ignored -> new ListCell<>() {
            @Override protected void updateItem(EntityResponder r, boolean empty) {
                super.updateItem(r, empty);
                setText(empty || r == null ? null : service.userName(r.getUserId()) + " · "
                        + (service.isOnline(r.getUserId()) ? "Online" : "Offline") + " · " + (r.isOnDuty() ? "On duty" : "Off duty"));
            }
        });
        TextField responderSearch = new TextField(); responderSearch.setPromptText("Find an existing user by name or identifier");
        ComboBox<UserAccount> user = new ComboBox<>(); user.setMaxWidth(Double.MAX_VALUE); user.setId("responderChoice");
        user.setConverter(new StringConverter<>() {
            public String toString(UserAccount u) { return u == null ? "" : u.getDisplayName() + " (@" + u.getUsername() + ")"; }
            public UserAccount fromString(String text) { return null; }
        });
        long[] editing = {0};
        Runnable refresh = () -> {
            var selectedUser = user.getValue();
            var selectedMember = members.getSelectionModel().getSelectedItem();
            String q = entitySearch.getText().strip().toLowerCase(Locale.ROOT);
            entities.setItems(FXCollections.observableArrayList(service.getEntities().stream().filter(e ->
                    (e.getAccount().getDisplayName() + " " + e.getAccount().getUsername()).toLowerCase(Locale.ROOT).contains(q)).toList()));
            entities.getItems().stream().filter(entity -> entity.getId() == editing[0]).findFirst()
                    .ifPresent(entities.getSelectionModel()::select);
            members.setItems(FXCollections.observableArrayList(service.getResponders().stream().filter(r -> r.getEntityId() == editing[0]).toList()));
            if (selectedMember != null && selectedMember.getEntityId() == editing[0]) members.getItems().stream()
                    .filter(member -> member.getUserId() == selectedMember.getUserId())
                    .findFirst().ifPresent(members.getSelectionModel()::select);
            String query = responderSearch.getText().strip().toLowerCase(Locale.ROOT);
            user.setItems(FXCollections.observableArrayList(service.users().stream().filter(u -> u.getStatus() == UserStatus.ACTIVE)
                    .filter(u -> (u.getDisplayName() + " " + u.getUsername()).toLowerCase(Locale.ROOT).contains(query))
                    .filter(u -> service.getResponders().stream().noneMatch(r -> r.getEntityId() == editing[0] && r.getUserId() == u.getId()))
                    .sorted(java.util.Comparator.comparing(UserAccount::getDisplayName, String.CASE_INSENSITIVE_ORDER)
                            .thenComparingLong(UserAccount::getId)).toList()));
            if (selectedUser != null && user.getItems().contains(selectedUser)) user.setValue(selectedUser);
        };
        entities.setCellFactory(ignored -> new ListCell<>() {
            @Override protected void updateItem(OrganizationalEntity e, boolean empty) {
                super.updateItem(e, empty); setText(null); setGraphic(null);
                if (empty || e == null) return;
                Label title = new Label(e.getAccount().getDisplayName()); title.setWrapText(true);
                Label status = new Label(e.isEnabled() ? (service.isEntityAvailable(e.getId()) ? "Available" : "Unavailable") : "Disabled");
                setGraphic(new HBox(8, com.chatsystem.shared.ui.AccountAvatar.create(e.getAccount()), new VBox(4, title, status)));
            }
        });
        Button fresh = new Button("+ New entity"); fresh.setOnAction(event -> {
            editing[0] = 0; entities.getSelectionModel().clearSelection(); name.clear(); identifier.clear(); description.clear(); avatar.clear(); enabled.setSelected(true); refresh.run();
        });
        entities.getSelectionModel().selectedItemProperty().addListener((o, a, e) -> {
            if (e == null || editing[0] == e.getId()) return;
            editing[0] = e.getId(); name.setText(e.getAccount().getDisplayName()); identifier.setText(e.getAccount().getUsername());
            description.setText(e.getAccount().getBio()); avatar.setText(e.getAccount().getAvatar()); enabled.setSelected(e.isEnabled()); refresh.run();
        });
        Button chooseAvatar = new Button("Choose avatar"); chooseAvatar.setOnAction(event -> {
            FileChooser chooser = new FileChooser(); chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            var file = chooser.showOpenDialog(owner); if (file != null) avatar.setText(file.toURI().toString());
        });
        chooseAvatar.setVisible(!remote);
        chooseAvatar.setManaged(!remote);
        Button save = new Button("Save entity"); save.setId("saveEntityButton"); save.getStyleClass().add("primary-button");
        save.setOnAction(event -> {
            long id = editing[0];
            String displayName = name.getText(), key = identifier.getText(), bio = description.getText(), image = avatar.getText();
            boolean active = enabled.isSelected();
            AccountTasks.run(service, feedback, "Saving…", () -> service.save(id, displayName, key, bio, image, active), result -> {
                if (!dialog.isShowing()) return;
                if (!result.isSuccess()) { feedback.setText(result.errors().get(0).message()); return; }
                editing[0] = result.value().orElseThrow().getId();
                refresh.run();
                feedback.setText("Entity saved");
            });
        });
        Button add = new Button("Add responder"); add.setId("addResponderButton"); add.setOnAction(event -> {
            if (editing[0] == 0 || user.getValue() == null) { feedback.setText("Save an entity and choose a user first"); return; }
            long id = editing[0], userId = user.getValue().getId();
            AccountTasks.run(service, feedback, "Adding…", () -> service.addResponder(id, userId), result ->
                    feedback.setText(result.isSuccess() ? "Responder added" : result.errors().get(0).message()));
        });
        Button remove = new Button("Remove selected"); remove.setOnAction(event -> {
            var member = members.getSelectionModel().getSelectedItem(); if (member == null) { feedback.setText("Choose a responder"); return; }
            long id = editing[0], userId = member.getUserId();
            AccountTasks.run(service, feedback, "Removing…", () -> service.removeResponder(id, userId), result ->
                    feedback.setText(result.isSuccess() ? "Responder removed" : result.errors().get(0).message()));
        });
        entitySearch.textProperty().addListener((o, a, b) -> refresh.run()); responderSearch.textProperty().addListener((o, a, b) -> refresh.run());
        VBox form = new VBox(8, new Label("Entity name"), name, new Label("Identifier"), identifier, new Label("Description"), description,
                new HBox(8, avatar, chooseAvatar), enabled, save, new Label("Authorized responders"), members, responderSearch, user, new HBox(8, add, remove), feedback);
        form.setPrefWidth(460); form.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(new HBox(12, new VBox(8, entitySearch, entities, fresh), form));
        InvalidationListener changes = ignored -> refresh.run(); service.revisionProperty().addListener(changes);
        dialog.setOnHidden(event -> service.revisionProperty().removeListener(changes));
        refresh.run();
        dialog.show();
        if (service instanceof RemoteEntityService server) {
            Button reload = new Button("Refresh");
            Runnable load = () -> AccountTasks.run(service, feedback, "Loading organizations…", server::loadAdministration,
                    result -> { if (dialog.isShowing()) feedback.setText(result.isSuccess() ? "" : result.errors().get(0).message()); });
            reload.setOnAction(event -> load.run());
            form.getChildren().add(reload);
            load.run();
        }
    }
}
