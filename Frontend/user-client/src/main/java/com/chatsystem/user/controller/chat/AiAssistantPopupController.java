package com.chatsystem.user.controller.chat;

import com.chatsystem.shared.service.AssistantService;
import com.chatsystem.shared.ui.ServiceTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.Objects;
import java.util.function.Consumer;

public final class AiAssistantPopupController {
    private final AssistantService assistant;
    private Consumer<String> apply;
    private String mode = "REWRITE";
    private long revision;
    @FXML private TextArea promptField;
    @FXML private Label responseLabel, feedbackLabel;
    @FXML private Button applyDraftButton;
    @FXML private ToggleButton rewriteButton, suggestButton;

    public AiAssistantPopupController(AssistantService assistant) { this.assistant = Objects.requireNonNull(assistant); }
    @FXML private void initialize() {
        promptField.textProperty().addListener((o, a, b) -> { revision++; applyDraftButton.setDisable(true); });
        applyDraftButton.setDisable(true);
    }
    public void present(long id) { }
    public void present(long id, String draft, Consumer<String> callback) { apply = callback; prefill(draft); }
    public void prefill(String draft) { promptField.setText(Objects.requireNonNullElse(draft, "")); }
    @FXML private void rewrite() { mode = "REWRITE"; rewriteButton.setSelected(true); suggestButton.setSelected(false); revision++; applyDraftButton.setDisable(true); }
    @FXML private void suggest() { mode = "SUGGEST"; rewriteButton.setSelected(false); suggestButton.setSelected(true); revision++; applyDraftButton.setDisable(true); }

    @FXML private void send() {
        String draft = promptField.getText(), selectedMode = mode; long captured = revision;
        responseLabel.setText(""); applyDraftButton.setDisable(true);
        ServiceTasks.run(assistant, feedbackLabel, "Generating draft…", () -> assistant.suggest(selectedMode, draft), result -> {
            if (captured != revision) { feedbackLabel.setText("The draft changed. Generate again to use the latest text."); return; }
            if (!result.isSuccess()) { feedbackLabel.setText(result.errors().get(0).message()); return; }
            String singleLine = result.value().orElseThrow().strip().replaceAll("\\h*\\R[\\h\\v]*", " ");
            responseLabel.setText(singleLine);
            feedbackLabel.setText("");
            applyDraftButton.setDisable(apply == null);
        });
    }

    @FXML public void applyToDraft() {
        if (apply == null || applyDraftButton.isDisabled()) return;
        apply.accept(responseLabel.getText()); close();
    }
    @FXML private void close() { promptField.getScene().getWindow().hide(); }
}
