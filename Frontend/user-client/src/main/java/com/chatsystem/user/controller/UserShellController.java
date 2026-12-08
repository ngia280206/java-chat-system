package com.chatsystem.user.controller;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.user.navigation.UserNavigator;
import com.chatsystem.user.navigation.UserRoute;
import com.chatsystem.user.navigation.ViewRequest;
import com.chatsystem.user.ui.DisabledControlSupport;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class UserShellController {
    private record Identity(long id, String name) { @Override public String toString() { return name; } }
    @FXML private javafx.scene.control.ComboBox<Identity> identityChoice;
    @FXML private javafx.scene.layout.VBox entityDutyBox;
    private boolean refreshingIdentity;
    private final Label dutyFeedback = new Label();
    private final javafx.beans.InvalidationListener entityChanges = ignored -> refreshIdentities();
    private final UserSession session;
    private final UserNavigator navigator;
    private Map<UserRoute, Button> navigationButtons;

    @FXML private Button chatsButton;
    @FXML private Button friendsButton;
    @FXML private Button groupsButton;
    @FXML private Button reportsButton;
    @FXML private Button profileButton;
    @FXML private Button settingsButton;
    @FXML private Button helpButton;
    @FXML private StackPane helpWrapper;
    @FXML private Label currentUserName;
    @FXML private Label currentUserInitials;
    @FXML private StackPane contentHost;
    @FXML private Label syncStatus;

    public void showSync(com.chatsystem.shared.network.ClientSyncService sync) {
        if (syncStatus != null && sync != null) {
            syncStatus.textProperty().unbind();
            syncStatus.textProperty().bind(sync.statusProperty());
        }
    }

    public UserShellController(UserSession session, UserNavigator navigator) {
        this.session = Objects.requireNonNull(session);
        this.navigator = Objects.requireNonNull(navigator);
    }

    @FXML
    private void initialize() {
        navigationButtons = Map.of(UserRoute.CHAT_HOME, chatsButton, UserRoute.FRIENDS, friendsButton,
                UserRoute.GROUP_MANAGEMENT, groupsButton, UserRoute.SPAM_REPORTS, reportsButton,
                UserRoute.PROFILE, profileButton, UserRoute.SETTINGS, settingsButton);
        navigationButtons.forEach((route, button) -> button.setOnAction(event -> navigator.navigate(ViewRequest.of(route))));
        DisabledControlSupport.install(helpButton, helpWrapper,
                "Help and support are unavailable because no support destination is defined.");
        // The shell is created for one authenticated identity and discarded at sign out.
        UserAccount user = Objects.requireNonNull(session.getCurrentUser(), "Authenticated shell requires a user");
        currentUserName.textProperty().bind(user.displayNameProperty());
        identityChoice.setVisible(navigator.entities().isAvailable()); identityChoice.setManaged(navigator.entities().isAvailable());
        entityDutyBox.setVisible(navigator.entities().isAvailable()); entityDutyBox.setManaged(navigator.entities().isAvailable());
        if (navigator.entities().isAvailable()) {
            identityChoice.setOnAction(event -> { if (!refreshingIdentity && identityChoice.getValue() != null) navigator.entities().scope().select(identityChoice.getValue().id()); });
            navigator.entities().revisionProperty().addListener(new javafx.beans.WeakInvalidationListener(entityChanges));
            navigator.entities().scope().entityIdProperty().addListener(new javafx.beans.WeakInvalidationListener(entityChanges));
            refreshIdentities();
            if (!(navigator.entities() instanceof com.chatsystem.shared.remote.RemoteEntityService)) {
                syncStatus.setText("Frontend demo · Shared mock data");
            }
        }
        dutyFeedback.getStyleClass().add("tiny-muted");
        dutyFeedback.setWrapText(true);
        dutyFeedback.visibleProperty().bind(dutyFeedback.textProperty().isNotEmpty());
        dutyFeedback.managedProperty().bind(dutyFeedback.visibleProperty());
        currentUserInitials.textProperty().bind(Bindings.createStringBinding(
                () -> Stream.of(user.getDisplayName().trim().split("\\s+"))
                        .filter(part -> !part.isEmpty()).limit(2)
                        .map(part -> part.substring(0, 1).toUpperCase(java.util.Locale.ROOT))
                        .collect(Collectors.joining()), user.displayNameProperty()));
    }

    private void refreshIdentities() {
        if (identityChoice == null || !navigator.entities().isAvailable()) return;
        refreshingIdentity = true;
        try {
            var service = navigator.entities();
            var choices = new java.util.ArrayList<Identity>(); choices.add(new Identity(0, "Personal identity"));
            entityDutyBox.getChildren().clear();
            for (var entity : service.getEntities()) if (service.represents(entity.getId())) {
                choices.add(new Identity(entity.getId(), entity.getAccount().getDisplayName()));
                var duty = new javafx.scene.control.CheckBox(entity.getAccount().getDisplayName() + " · On duty");
                duty.setSelected(service.isOnDuty(entity.getId())); duty.setWrapText(true);
                duty.disableProperty().bind(dutyFeedback.disableProperty());
                duty.setOnAction(event -> {
                    boolean onDuty = duty.isSelected();
                    com.chatsystem.user.ui.ServiceTasks.run(service, dutyFeedback, "Updating duty…",
                            () -> service.setDuty(entity.getId(), onDuty), result -> {
                                if (!result.isSuccess()) duty.setSelected(service.isOnDuty(entity.getId()));
                                dutyFeedback.setText(result.isSuccess() ? "" : result.errors().get(0).message());
                            });
                });
                entityDutyBox.getChildren().add(duty);
            }
            if (service instanceof com.chatsystem.shared.remote.RemoteEntityService) entityDutyBox.getChildren().add(dutyFeedback);
            identityChoice.getItems().setAll(choices);
            choices.stream().filter(choice -> choice.id() == service.scope().getEntityId()).findFirst().ifPresent(identityChoice::setValue);
        } finally { refreshingIdentity = false; }
    }
    public void show(ViewRequest request, Parent content) {
        contentHost.getChildren().setAll(content);
        navigationButtons.forEach((route, button) -> {
            button.getStyleClass().removeAll("nav-active", "nav-button");
            button.getStyleClass().add(route == request.route().sidebarRoute() ? "nav-active" : "nav-button");
        });
    }
}
