package com.chatsystem.user.controller.chat;

import com.chatsystem.shared.model.*;
import com.chatsystem.shared.service.EntityService;
import com.chatsystem.shared.remote.RemoteEntityService;
import com.chatsystem.user.navigation.*;
import com.chatsystem.user.ui.ServiceTasks;
import javafx.beans.InvalidationListener;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.util.Locale;

/** Small selectors using the existing dialog/list conventions; chat stays in the existing route. */
public final class EntityDialogs {
    private EntityDialogs() { }
    public static void quickConnect(EntityService service, UserNavigator navigator, Window owner) {
        if (!service.isAvailable() || service.scope().getEntityId() != 0) return;
        Dialog<Void> dialog = new Dialog<>(); dialog.initOwner(owner); dialog.initModality(javafx.stage.Modality.WINDOW_MODAL);
        dialog.setTitle(service instanceof RemoteEntityService ? "Quick Connect" : "Quick Connect · Frontend demo");
        dialog.getDialogPane().getStylesheets().add(navigator.stylesheet());
        TextField search = new TextField(); search.setPromptText("Search organizations"); search.setId("entitySearchField");
        var filtered = new FilteredList<>(service.getEntities());
        ListView<OrganizationalEntity> list = new ListView<>(filtered); list.setId("entityList"); list.setPrefSize(480, 300);
        Runnable filter = () -> {
            String q = search.getText().strip().toLowerCase(Locale.ROOT);
            filtered.setPredicate(e -> service.discoverableEntities().contains(e) && (e.getAccount().getDisplayName() + " " + e.getAccount().getUsername() + " " + e.getAccount().getBio()).toLowerCase(Locale.ROOT).contains(q));
            list.refresh();
        };
        list.setCellFactory(ignored -> new ListCell<>() {
            @Override protected void updateItem(OrganizationalEntity entity, boolean empty) {
                super.updateItem(entity, empty); setText(null); setGraphic(null);
                if (empty || entity == null) return;
                Label name = new Label(entity.getAccount().getDisplayName()); name.getStyleClass().add("small-heading");
                Label description = new Label(entity.getAccount().getBio()); description.setWrapText(true);
                Label availability = new Label(service.isEntityAvailable(entity.getId()) ? "Responders available" : "No responders available · Requests queue");
                availability.getStyleClass().add("tiny-muted");
                setGraphic(new HBox(12, com.chatsystem.shared.ui.AccountAvatar.create(entity.getAccount()), new VBox(4, name, description, availability)));
            }
        });
        list.setPlaceholder(new Label("No organizations match your search"));
        search.textProperty().addListener((o, a, b) -> filter.run()); filter.run();
        Label feedback = new Label(); feedback.setWrapText(true);
        ButtonType connect = new ButtonType("Connect", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(connect, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(new VBox(12, search, list, feedback));
        ((Button) dialog.getDialogPane().lookupButton(connect)).addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume(); var selected = list.getSelectionModel().getSelectedItem();
            if (selected == null) { feedback.setText("Choose an organization"); return; }
            ServiceTasks.run(service, feedback, "Connecting…", () -> service.open(selected.getId()), result -> {
                if (!dialog.isShowing()) return;
                if (!result.isSuccess()) { feedback.setText(result.errors().get(0).message()); return; }
                dialog.close();
                navigator.navigate(ViewRequest.conversation(UserRoute.CHAT_PRIVATE, result.value().orElseThrow().getId()));
            });
        });
        InvalidationListener changes = ignored -> filter.run(); service.revisionProperty().addListener(changes);
        dialog.setOnHidden(event -> service.revisionProperty().removeListener(changes)); dialog.show();
    }
    public static void transfer(EntityService service, Conversation conversation, long current, Window owner, String stylesheet, Label feedback) {
        var candidates = service.eligibleResponders(conversation.getEntityId()).stream()
                .filter(user -> user.getId() != current && user.getId() != conversation.getRequesterId()).toList();
        if (candidates.isEmpty()) { feedback.setText("No other online, on-duty responders are available"); return; }
        ChoiceDialog<UserAccount> dialog = new ChoiceDialog<>(candidates.get(0), candidates);
        dialog.initOwner(owner); dialog.initModality(javafx.stage.Modality.WINDOW_MODAL); dialog.setTitle("Transfer conversation"); dialog.setHeaderText("Choose an available responder; history stays with this conversation");
        dialog.getDialogPane().getStylesheets().add(stylesheet);
        // ChoiceDialog renders items via toString; supply its established account-name converter.
        for (var node : dialog.getDialogPane().lookupAll(".combo-box")) if (node instanceof ComboBox<?> box) {
            @SuppressWarnings("unchecked") var users = (ComboBox<UserAccount>) box;
            users.setConverter(NewConversationDialogController.names());
        }
        dialog.showAndWait().ifPresent(user -> ServiceTasks.run(service, feedback, "Transferring…",
                () -> service.transfer(conversation.getId(), user.getId()), result ->
                        feedback.setText(result.isSuccess() ? "Conversation transferred" : result.errors().get(0).message())));
    }
}
