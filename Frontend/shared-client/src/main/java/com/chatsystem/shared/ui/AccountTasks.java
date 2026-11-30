package com.chatsystem.shared.ui;

import javafx.application.Platform;
import javafx.scene.control.Label;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Reads form inputs before dispatch. Delivers results and session notifications on JavaFX. */
public final class AccountTasks {
    private AccountTasks() {}

    public static void publish(Runnable update) {
        if (Platform.isFxApplicationThread()) {
            update.run();
            return;
        }
        CompletableFuture.runAsync(update, Platform::runLater).join();
    }

    public static <T> void run(Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        var form = feedback.getScene().getRoot();
        if (form.isDisabled()) return;
        form.setDisable(true);
        feedback.setText(pending);
        CompletableFuture.supplyAsync(action).whenCompleteAsync((result, error) -> {
            form.setDisable(false);
            if (error == null) done.accept(result);
            else feedback.setText("Could not complete the request. Please try again.");
        }, Platform::runLater);
    }
}
