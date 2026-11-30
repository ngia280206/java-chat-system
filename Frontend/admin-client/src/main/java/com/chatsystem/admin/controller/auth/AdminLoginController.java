package com.chatsystem.admin.controller.auth;

import com.chatsystem.admin.navigation.AdminNavigator;
import com.chatsystem.shared.service.AuthService;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public final class AdminLoginController {
    private final AuthService auth;
    private final AdminNavigator navigator;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label feedbackLabel;

    public AdminLoginController(AuthService auth, AdminNavigator navigator) {
        this.auth = auth;
        this.navigator = navigator;
    }

    @FXML private void submit() {
        String email = emailField.getText();
        String password = passwordField.getText();
        AccountTasks.run(feedbackLabel, "Signing in…", () -> {
            var login = auth.login(email, password, false);
            if (!login.isSuccess()) return login.errors().get(0).message();
            if ("ADMIN".equals(login.value().orElseThrow().getSystemRole())) return "";
            auth.logout();
            return "Administrator access is required.";
        }, message -> {
            passwordField.clear();
            if (message.isEmpty()) navigator.showDashboard();
            else feedbackLabel.setText(message);
        });
    }
}
