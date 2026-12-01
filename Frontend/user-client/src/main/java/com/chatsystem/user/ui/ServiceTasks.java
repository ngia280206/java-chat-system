package com.chatsystem.user.ui;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.remote.RemoteService;
import javafx.application.Platform;
import javafx.scene.control.Label;

/** Dispatch remote calls without blocking JavaFX; local preview services remain synchronous. */
public final class ServiceTasks {
    private ServiceTasks() { }

    public static <T> void run(Object service, Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        if (!(service instanceof RemoteService remote)) { done.accept(action.get()); return; }
        if (feedback.isDisabled()) return;
        String token = remote.sessionToken();
        feedback.setDisable(true);
        feedback.setText(pending);
        CompletableFuture.supplyAsync(() -> {
            try { return remote.withSession(token, action::get); }
            catch (java.io.IOException e) { throw new java.util.concurrent.CompletionException(e); }
        }).whenCompleteAsync((result, error) -> {
            feedback.setDisable(false);
            if (remote.isClosed() || !Objects.equals(token, remote.sessionToken()) || feedback.getScene() == null) return;
            if (error == null) done.accept(result);
            else feedback.setText("Không thể hoàn thành yêu cầu. Hãy thử lại.");
        }, Platform::runLater);
    }
}
