package com.chatsystem.user.controller.auth;

import com.chatsystem.shared.service.AuthService;
import com.chatsystem.user.navigation.UserNavigator;
import com.chatsystem.user.navigation.UserRoute;
import com.chatsystem.user.navigation.ViewRequest;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public final class RegisterController {
    private final AuthService auth;
    private final UserNavigator navigator;
    @FXML private TextField displayNameField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private CheckBox termsCheckBox;
    @FXML private Label feedbackLabel;

    public RegisterController(AuthService auth, UserNavigator navigator) {
        this.auth = auth;
        this.navigator = navigator;
    }

    @FXML private void submit() {
        String name = displayNameField.getText();
        String email = emailField.getText();
        String password = passwordField.getText();
        String confirm = confirmPasswordField.getText();
        boolean accepted = termsCheckBox.isSelected();
        AccountTasks.run(feedbackLabel, "Creating account…", () -> auth.register(name, email, password, confirm, accepted), result -> {
            if (result.isSuccess()) navigator.showLogin(email, "Account created. Sign in to continue.");
            else AuthFeedback.errors(feedbackLabel, result);
        });
    }

    @FXML private void back() { navigator.navigate(ViewRequest.of(UserRoute.LOGIN)); }
}
