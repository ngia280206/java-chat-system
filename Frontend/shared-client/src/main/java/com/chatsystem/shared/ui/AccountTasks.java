package com.chatsystem.shared.ui;

import com.chatsystem.shared.remote.RemoteService;
import javafx.application.Platform;
import javafx.scene.control.Label;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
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

    public static <T> void run(Object service, Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        if (!(service instanceof RemoteService remote)) {
            done.accept(action.get());
            return;
        }
        if (feedback.isDisabled()) return;
        String token = remote.sessionToken();
        feedback.setDisable(true);
        feedback.setText(pending);
        CompletableFuture.supplyAsync(() -> {
            try { return remote.withSession(token, action::get); }
            catch (IOException error) { throw new CompletionException(error); }
        }).whenCompleteAsync((result, error) -> {
            feedback.setDisable(false);
            if (remote.isClosed() || !Objects.equals(token, remote.sessionToken()) || feedback.getScene() == null) return;
            if (error == null) done.accept(result);
            else feedback.setText("Không thể hoàn thành yêu cầu. Hãy thử lại.");
        }, Platform::runLater);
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
