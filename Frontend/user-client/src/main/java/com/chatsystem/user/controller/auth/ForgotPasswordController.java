package com.chatsystem.user.controller.auth;

import com.chatsystem.shared.service.AuthService;
import com.chatsystem.user.navigation.UserNavigator;
import com.chatsystem.user.navigation.UserRoute;
import com.chatsystem.user.navigation.ViewRequest;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public final class ForgotPasswordController {

    private final AuthService auth;
    private final UserNavigator navigator;
    @FXML
    private TextField emailField;
    @FXML
    private Label feedbackLabel;

    public ForgotPasswordController(AuthService auth, UserNavigator navigator) {
        this.auth = auth;
        this.navigator = navigator;
    }

    @FXML
    private void submit() {
        String email = emailField.getText().strip();
        AccountTasks.run(feedbackLabel, "Sending recovery email…", () -> auth.beginPasswordReset(email), result -> {
            if (result.isSuccess()) navigator.showLogin(email, "Check your email for your new password.");
            else AuthFeedback.errors(feedbackLabel, result);
        });
    }

    @FXML
    private void back() {
        navigator.navigate(ViewRequest.of(UserRoute.LOGIN));
    }
}
