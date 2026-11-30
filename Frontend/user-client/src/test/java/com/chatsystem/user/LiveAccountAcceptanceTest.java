package com.chatsystem.user;

import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="CHAT_ACCEPTANCE_INBOX", matches=".+")
class LiveAccountAcceptanceTest extends JavaFxTestSupport {
    private static final String EMAIL = "acceptance@example.test";
    private Stage stage;

    private void start() {
        stage = new Stage();
        new UserMain().start(stage);
    }
    private <T> T node(String id, Class<T> type) {
        return type.cast(java.util.Objects.requireNonNull(stage.getScene().lookup("#" + id), id));
    }
    private void text(String id, String value) { node(id, TextInputControl.class).setText(value); }
    private void click(String id) { fireAndAwait(node(id, Button.class)); }
    private void login(String password) {
        text("emailField", EMAIL); text("passwordField", password); click("submitButton");
    }
    private void signOut() { click("settingsButton"); click("signOutButton"); }

    @Test void createAndEdit() throws Exception {
        onFx(() -> {
            start();
            try {
                click("registerButton");
                text("displayNameField", "Acceptance"); text("emailField", EMAIL);
                text("passwordField", "InitialPass123!"); text("confirmPasswordField", "InitialPass123!");
                node("termsCheckBox", CheckBox.class).setSelected(true); click("submitButton");
                assertTrue(node("feedbackLabel", Label.class).getText().contains("Account created"));
                login("InitialPass123!");
                click("profileButton");
                text("displayNameField", "Saved Profile"); text("addressField", "Da Lat");
                node("birthPicker", DatePicker.class).setValue(LocalDate.of(2000, 2, 29));
                node("genderChoice", ChoiceBox.class).getSelectionModel().select("Other");
                click("saveProfileButton");
                assertEquals("Profile saved", node("accountFeedbackLabel", Label.class).getText());
                click("settingsButton"); click("changePasswordButton");
                text("currentPasswordField", "InitialPass123!"); text("newPasswordField", "Reopened123!");
                text("confirmPasswordField", "Reopened123!"); click("updatePasswordButton");
                assertEquals("Password updated", node("accountFeedbackLabel", Label.class).getText());
                signOut();
            } finally { stage.close(); }
        });
    }

    @Test void reopenAndRecoverFromMailbox() throws Exception {
        onFx(() -> {
            start();
            try {
                login("InitialPass123!");
                assertNotNull(stage.getScene().lookup("#emailField"));
                login("Reopened123!");
                click("profileButton");
                assertEquals("Saved Profile", node("displayNameField", TextField.class).getText());
                assertEquals("Da Lat", node("addressField", TextField.class).getText());
                assertEquals(LocalDate.of(2000, 2, 29), node("birthPicker", DatePicker.class).getValue());
                assertEquals("Other", node("genderChoice", ChoiceBox.class).getValue());
                assertTrue(node("usernameField", TextField.class).getText().matches("user[0-9]{16}"));
                signOut();
                click("forgotPasswordButton"); text("emailField", EMAIL); click("submitButton");
                assertTrue(node("feedbackLabel", Label.class).getText().contains("Check your email"));
                String received = Files.readString(Path.of(System.getenv("CHAT_ACCEPTANCE_INBOX"))).strip();
                assertFalse(received.isEmpty());
                login("Reopened123!");
                assertNotNull(stage.getScene().lookup("#emailField"));
                login(received);
                assertEquals("Saved Profile", node("currentUserName", Label.class).getText());
                signOut();
                return null;
            } finally { stage.close(); }
        });
    }
}
