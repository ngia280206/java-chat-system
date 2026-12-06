package com.chatsystem.shared.ui;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.remote.RemoteService;
import javafx.application.Platform;
import javafx.scene.control.Label;

public final class ServiceTasks {
    private ServiceTasks() { }

    public static <T> void run(Object service, Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        if (feedback.isDisabled()) return;
        execute(service, feedback, pending, action, done);
    }

    public static <T> void latest(Object service, Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        execute(service, feedback, pending, action, done);
    }

    private static <T> void execute(Object service, Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        if (!(service instanceof RemoteService remote)) {
            done.accept(action.get());
            return;
        }
        Object revision = new Object();
        feedback.setUserData(revision);
        String token = remote.sessionToken();
        feedback.setDisable(true);
        feedback.setText(pending);
        CompletableFuture.supplyAsync(() -> {
            try { return remote.withSession(token, action::get); }
            catch (java.io.IOException e) { throw new CompletionException(e); }
        }).whenCompleteAsync((result, error) -> {
            if (feedback.getUserData() != revision) return;
            feedback.setDisable(false);
            if (remote.isClosed() || !Objects.equals(token, remote.sessionToken()) || feedback.getScene() == null) return;
            if (error == null) done.accept(result);
            else {
                Throwable cause = error;
                while (cause.getCause() != null) cause = cause.getCause();
                feedback.setText(Objects.requireNonNullElse(cause.getMessage(), "Không thể hoàn thành yêu cầu."));
            }
        }, Platform::runLater);
    }
}
