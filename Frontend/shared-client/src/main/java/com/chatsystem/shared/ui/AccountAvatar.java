package com.chatsystem.shared.ui;

import com.chatsystem.shared.model.UserAccount;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.*;
import javafx.scene.layout.StackPane;
import java.net.URI;
import java.nio.file.*;

/** Existing avatar shape with an image or initials fallback. */
public final class AccountAvatar {
    private AccountAvatar() { }
    public static Node create(UserAccount account) {
        StackPane pane = new StackPane(); pane.getStyleClass().add("avatar");
        pane.setMinSize(40, 40); pane.setMaxSize(40, 40);
        String name = account.getDisplayName().strip();
        Label initials = new Label(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT));
        initials.getStyleClass().add("avatar-label"); pane.getChildren().add(initials);
        try {
            URI uri = URI.create(account.getAvatar());
            boolean web = "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme());
            boolean local = "file".equalsIgnoreCase(uri.getScheme()) && Files.isRegularFile(Path.of(uri));
            if (web || local) {
                Image image = new Image(uri.toString(), 40, 40, true, true, web);
                Runnable show = () -> {
                    if (image.isError() || image.getProgress() < 1) return;
                    ImageView view = new ImageView(image);
                    view.setFitWidth(40); view.setFitHeight(40); view.setPreserveRatio(true);
                    pane.getChildren().setAll(view);
                };
                if (web) image.progressProperty().addListener((observable, before, after) -> show.run());
                show.run();
            }
        } catch (IllegalArgumentException ignored) { /* Empty, missing or invalid avatar uses initials. */ }
        return pane;
    }
}
