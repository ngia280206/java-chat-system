package com.chatsystem.admin.controller;

import com.chatsystem.admin.navigation.*;
import javafx.fxml.FXML; import javafx.scene.Parent; import javafx.scene.control.Button; import javafx.scene.layout.StackPane;
import java.util.*;
public final class AdminShellController {
    private final AdminNavigator navigator; private Map<AdminRoute,Button> buttons;
    @FXML private Button dashboardButton,analyticsButton,usersButton,groupsButton,moderationButton;
    @FXML private StackPane contentHost;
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
    }
    public void show(ViewRequest request, Parent content){ contentHost.getChildren().setAll(content); buttons.forEach((r,b)->{b.getStyleClass().removeAll("nav-active","nav-button");b.getStyleClass().add(r==request.route().sidebarRoute()?"nav-active":"nav-button");}); }
}
