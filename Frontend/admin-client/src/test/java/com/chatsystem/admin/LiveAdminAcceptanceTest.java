package com.chatsystem.admin;

import com.chatsystem.admin.navigation.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CHAT_ACCEPTANCE_INBOX", matches=".+")
class LiveAdminAcceptanceTest extends JavaFxTestSupport {
    @Test void dashboardRequiresAdminAndLogoutRevokesAccess() throws Exception {
        onFx(() -> {
            Stage stage = new Stage();
            try {
                var context = new AdminApplicationContext();
                var nav = new AdminNavigator(stage, context);
                nav.start(); stage.show();
                nav.showDashboard(); assertEquals(AdminRoute.LOGIN, nav.currentRequest().route());
                for (String email : java.util.List.of("alex.morgan@example.com", "admin@relay.example")) {
                    ((TextField)stage.getScene().lookup("#emailField")).setText(email);
                    ((PasswordField)stage.getScene().lookup("#passwordField")).setText("DemoPass123!");
                    click((Button)stage.getScene().lookup("#submitButton"));
                    if (email.startsWith("alex")) {
                        assertEquals(AdminRoute.LOGIN, nav.currentRequest().route());
                        assertTrue(((Label) stage.getScene().lookup("#feedbackLabel")).getText().contains("Administrator"));
                        assertFalse(context.session().isAuthenticated());
                    }
                }
                assertEquals(AdminRoute.DASHBOARD, nav.currentRequest().route());
                assertEquals("ADMIN", context.session().getCurrentUser().getSystemRole());
                click((Button)stage.getScene().lookup("#signOutButton"));
                assertFalse(context.session().isAuthenticated());
                nav.showDashboard(); assertEquals(AdminRoute.LOGIN, nav.currentRequest().route());
            } finally { stage.close(); }
            return null;
        });
    }

    private void click(Button button) {
        var root = button.getScene().getRoot();
        button.fire();
        if (!root.isDisabled()) return;
        Object key = new Object();
        javafx.beans.value.ChangeListener<Boolean> listener = (o, before, disabled) -> {
            if (!disabled) javafx.application.Platform.runLater(() -> javafx.application.Platform.exitNestedEventLoop(key, null));
        };
        root.disableProperty().addListener(listener);
        try { javafx.application.Platform.enterNestedEventLoop(key); }
        finally { root.disableProperty().removeListener(listener); }
    }
}
