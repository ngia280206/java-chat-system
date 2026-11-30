package com.chatsystem.user.controller.auth;

import com.chatsystem.shared.service.AuthService;
import com.chatsystem.user.navigation.UserNavigator;
import com.chatsystem.user.navigation.UserRoute;
import com.chatsystem.user.navigation.ViewRequest;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public final class LoginController {
    private final AuthService auth;
    private final UserNavigator navigator;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private CheckBox rememberEmailCheckBox;
    @FXML private Label feedbackLabel;

    public LoginController(AuthService auth, UserNavigator navigator) {
        this.auth = auth;
        this.navigator = navigator;
    }

    @FXML private void initialize() {
        emailField.setText(auth.getSession().getRememberedEmail());
        rememberEmailCheckBox.setSelected(!emailField.getText().isBlank());
    }

    public void present(String email, String message) {
        emailField.setText(email);
        AuthFeedback.message(feedbackLabel, message);
    }

    @FXML private void submit() {
        String email = emailField.getText();
        String password = passwordField.getText();
        boolean remember = rememberEmailCheckBox.isSelected();
        AccountTasks.run(feedbackLabel, "Signing in…", () -> auth.login(email, password, remember), result -> {
            if (!result.isSuccess()) AuthFeedback.errors(feedbackLabel, result);
        });
    }

    @FXML private void forgotPassword() { navigator.navigate(ViewRequest.of(UserRoute.FORGOT_PASSWORD)); }
    @FXML private void register() { navigator.navigate(ViewRequest.of(UserRoute.REGISTER)); }
}
