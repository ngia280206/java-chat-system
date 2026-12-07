package com.chatsystem.admin.ui;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.service.AdminService;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.time.LocalDate;
import java.util.Optional;

/** Account forms shared by remote and local administrator services. */
public final class AdminAccountDialogs {
    private AdminAccountDialogs() {}
    private static void style(Dialog<?> dialog, String stylesheet) {
        javafx.stage.Window.getWindows().stream().filter(javafx.stage.Window::isFocused).findFirst().ifPresent(dialog::initOwner);
        dialog.getDialogPane().getStylesheets().add(
                stylesheet);
        dialog.getDialogPane().setStyle("-fx-background-color: #15212E;");
    }
    public static Optional<UserAccount> showEditor(AdminService service, UserAccount user) {
        return showEditor(service, user, AdminAccountDialogs.class.getResource("/css/dark.css").toExternalForm());
    }
    public static Optional<UserAccount> showEditor(AdminService service, UserAccount user, String stylesheet) {
        boolean creating = user == null;
        Dialog<UserAccount> dialog = new Dialog<>();
        style(dialog, stylesheet);
        dialog.setTitle(creating ? "Add user" : "Edit user");
        ButtonType save = new ButtonType(creating ? "Add user" : "Save changes", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(save, ButtonType.CANCEL);
        TextField name = new TextField(creating ? "" : user.getDisplayName());
        TextField username = new TextField(creating ? "" : user.getUsername());
        TextField email = new TextField(creating ? "" : user.getEmail());
        TextField address = new TextField(creating ? "" : user.getAddress());
        DatePicker dob = new DatePicker(creating ? null : user.getDateOfBirth());
        PasswordField initialPassword = new PasswordField();
        ChoiceBox<String> gender = new ChoiceBox<>();
        gender.getItems().setAll("Not specified", "Male", "Female", "Other");
        gender.setValue(creating ? "Not specified" : user.getGender());
        Label feedback = new Label(); feedback.setWrapText(true); feedback.setStyle("-fx-text-fill: #EC657B;");
        GridPane grid = new GridPane(); grid.setHgap(12); grid.setVgap(11); grid.setPadding(new Insets(15));
        String[] captions = {"Full name", "Username", "Email", "Address", "Date of birth", "Gender"};
        Control[] fields = {name, username, email, address, dob, gender};
        for (int i = 0; i < fields.length; i++) {
            grid.add(new Label(captions[i]),0,i); grid.add(fields[i],1,i);
            fields[i].setPrefWidth(300);
        }
        int row = 6;
        if (creating) { grid.add(new Label("Initial password"), 0, row); grid.add(initialPassword, 1, row++); }
        grid.add(feedback,0,row,2,1);dialog.getDialogPane().setContent(grid);
        UserAccount[] saved = new UserAccount[1];
        dialog.setResultConverter(button -> button == save ? saved[0] : null);
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(save);
        saveButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            String fullName = name.getText(), handle = username.getText(), mail = email.getText(), location = address.getText();
            LocalDate birth = dob.getValue(); String selectedGender = gender.getValue(), password = initialPassword.getText();
            saveButton.setDisable(true);
            dialog.getDialogPane().lookupButton(ButtonType.CANCEL).setDisable(true);
            com.chatsystem.shared.ui.ServiceTasks.run(service, feedback, "Saving account…",
                    () -> creating ? service.createUser(fullName, handle, mail, location, birth, selectedGender, password)
                            : service.updateUser(user.getId(), fullName, handle, mail, location, birth, selectedGender), result -> {
                        if (!dialog.isShowing()) return;
                        saveButton.setDisable(false); dialog.getDialogPane().lookupButton(ButtonType.CANCEL).setDisable(false);
                        if (!result.isSuccess()) { feedback.setText(result.errors().get(0).message()); return; }
                        saved[0] = result.value().orElseThrow(); initialPassword.clear();
                        dialog.setResult(saved[0]); dialog.close();
                    });
        });
        return dialog.showAndWait();
    }
    public static boolean showPassword(AdminService service, UserAccount user) {
        return showPassword(service, user, AdminAccountDialogs.class.getResource("/css/dark.css").toExternalForm());
    }
    public static boolean showPassword(AdminService service, UserAccount user, String stylesheet) {
        Dialog<Boolean> dialog = new Dialog<>(); style(dialog, stylesheet); dialog.setTitle("Update password for @"+user.getUsername());
        ButtonType save = new ButtonType("Update password",ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(save,ButtonType.CANCEL);
        PasswordField password = new PasswordField(), repeat = new PasswordField();
        Label feedback = new Label(); feedback.setStyle("-fx-text-fill: #EC657B;");
        VBox form = new VBox(10, new Label("New password (min. 8 characters)"), password,
                new Label("Confirm new password"), repeat, feedback);
        form.setPadding(new Insets(16)); form.setPrefWidth(360); dialog.getDialogPane().setContent(form);
        boolean[] updated = new boolean[1];
        dialog.setResultConverter(button -> button == save ? updated[0] : false);
        ((Button)dialog.getDialogPane().lookupButton(save)).addEventFilter(javafx.event.ActionEvent.ACTION,e -> {
            if (!password.getText().equals(repeat.getText())) {feedback.setText("Passwords do not match");e.consume();return;}
            e.consume();
            String value = password.getText();
            com.chatsystem.shared.ui.ServiceTasks.run(service, feedback, "Updating password…",
                    () -> service.setUserPassword(user.getId(), value), result -> {
                        if (!result.isSuccess()) { feedback.setText(result.errors().get(0).message()); return; }
                        updated[0] = true; password.clear(); repeat.clear();
                        dialog.setResult(true); dialog.close();
                    });
        });
        return dialog.showAndWait().orElse(false);
    }
}
