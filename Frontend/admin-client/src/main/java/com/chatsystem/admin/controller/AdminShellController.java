package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*; import com.chatsystem.admin.ui.DisabledControlSupport;
import javafx.fxml.FXML; import javafx.scene.Parent; import javafx.scene.control.Button; import javafx.scene.layout.StackPane;
import java.util.*;
public final class AdminShellController {
    private final AdminNavigator navigator; private Map<AdminRoute,Button> buttons;
    @FXML private Button dashboardButton,analyticsButton,usersButton,groupsButton,moderationButton,settingsButton,helpButton;
    @FXML private StackPane settingsWrapper,helpWrapper,contentHost;
    private final com.chatsystem.shared.service.AuthService auth;
    @FXML private javafx.scene.control.Label logoutFeedback;
    @FXML private void logout() {
        com.chatsystem.shared.ui.AccountTasks.run(logoutFeedback, "Signing out…", () -> {
            auth.logout();
            return true;
        }, ignored -> navigator.showLogin());
    }
    public AdminShellController(AdminNavigator navigator, com.chatsystem.shared.service.AuthService auth){this.auth=auth;this.navigator=Objects.requireNonNull(navigator);}
    @FXML private void initialize(){
        buttons=Map.of(AdminRoute.DASHBOARD,dashboardButton,AdminRoute.ANALYTICS,analyticsButton,AdminRoute.USERS,usersButton,AdminRoute.GROUPS,groupsButton,AdminRoute.MODERATION,moderationButton);
        buttons.forEach((r,b)->b.setOnAction(e->{if(r==AdminRoute.MODERATION)navigator.navigateGeneralModeration();else navigator.navigate(ViewRequest.of(r));}));
        DisabledControlSupport.install(settingsButton,settingsWrapper,"Admin settings are unavailable because this demo has no admin settings screen.");
        DisabledControlSupport.install(helpButton,helpWrapper,"Help and support are unavailable because no support destination is defined.");
    }
    public void show(ViewRequest request, Parent content){ contentHost.getChildren().setAll(content); buttons.forEach((r,b)->{b.getStyleClass().removeAll("nav-active","nav-button");b.getStyleClass().add(r==request.route().sidebarRoute()?"nav-active":"nav-button");}); }
}
