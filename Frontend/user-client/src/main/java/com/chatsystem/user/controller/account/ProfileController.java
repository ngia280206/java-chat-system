package com.chatsystem.user.controller.account;

import com.chatsystem.shared.model.status.ProfileVisibility;
import com.chatsystem.shared.service.ProfileService;
import com.chatsystem.shared.session.UserSession;
import com.chatsystem.user.ui.DisabledControlSupport;
import com.chatsystem.shared.ui.AccountTasks;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;

public final class ProfileController {

    private final ProfileService profiles;
    private final UserSession session;
    @FXML
    private TextField displayNameField, usernameField, bioField, addressField;
    @FXML
    private DatePicker birthPicker;
    @FXML
    private ChoiceBox<String> genderChoice;
    @FXML
    private ChoiceBox<ProfileVisibility> visibilityChoice;
    @FXML
    private Label accountFeedbackLabel, profileEmailLabel, memberSinceLabel, accountStatusLabel, profileInitialsLabel, profileDisplayNameLabel, profileUsernameLabel;
    @FXML
    private Button previewButton, avatarButton;
    @FXML
    private StackPane previewWrapper, avatarWrapper;

    public ProfileController(ProfileService p, UserSession s) {
        profiles = p;
        session = s;
    }

    @FXML
    private void initialize() {
        var u = session.getCurrentUser();
        displayNameField.setText(u.getDisplayName());
        usernameField.setEditable(false);
        bioField.setEditable(false);
        visibilityChoice.setDisable(true);
        usernameField.setText(u.getUsername());
        bioField.setText(u.getBio());
        addressField.setText(u.getAddress());
        com.chatsystem.shared.ui.DisplayDates.configure(birthPicker);
        birthPicker.setValue(u.getDateOfBirth());
        genderChoice.getItems().setAll("Not specified", "Male", "Female", "Other");
        genderChoice.setValue(u.getGender());
        profileEmailLabel.setText(u.getEmail());
        memberSinceLabel.setText(com.chatsystem.shared.ui.DisplayDates.utcTimestamp(u.getCreatedAt()));
        accountStatusLabel.setText(u.getStatus().toString());
        profileDisplayNameLabel.setText(u.getDisplayName());
        profileUsernameLabel.setText("@" + u.getUsername());
        profileInitialsLabel.setText(initials(u.getDisplayName()));
        visibilityChoice.getItems().setAll(ProfileVisibility.values());
        visibilityChoice.setValue(u.getProfileVisibility());
        DisabledControlSupport.install(previewButton, previewWrapper, "Public profile preview is unavailable because no public profile screen is supplied.");
        DisabledControlSupport.install(avatarButton, avatarWrapper, "Avatar selection is unavailable in the frontend-only demo.");
    }

    @FXML
    private void save() {
        var user = session.getCurrentUser();
        String name = displayNameField.getText();
        String username = usernameField.getText();
        String bio = bioField.getText();
        var visibility = visibilityChoice.getValue();
        String address = addressField.getText();
        var birth = birthPicker.getValue();
        String gender = genderChoice.getValue();
        AccountTasks.run(accountFeedbackLabel, "Saving profile…",
                () -> profiles.updateProfile(name, username, bio, visibility, address, birth, gender), r -> {
            if (r.isSuccess() && user == session.getCurrentUser()) {
                var saved = r.value().orElseThrow();
                user.updateProfile(saved.getDisplayName(), saved.getUsername(), saved.getBio());
                user.updatePersonalDetails(saved.getAddress(), saved.getDateOfBirth(), saved.getGender());
                profileDisplayNameLabel.setText(saved.getDisplayName());
                profileInitialsLabel.setText(initials(saved.getDisplayName()));
            }
            accountFeedbackLabel.setText(r.isSuccess() ? "Profile saved" : r.errors().get(0).message());
        });
    }

    private static String initials(String name) {
        return java.util.Arrays.stream(name.strip().split("\\s+")).filter(s -> !s.isBlank()).limit(2).map(s -> s.substring(0, 1).toUpperCase()).collect(java.util.stream.Collectors.joining());
    }
}
