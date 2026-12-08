package com.chatsystem.user.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;

import com.chatsystem.shared.ui.AccountTasks;
import javafx.scene.control.Label;

/** Dispatch remote calls without blocking JavaFX; local preview services remain synchronous. */
public final class ServiceTasks {
    private ServiceTasks() { }

    public static <T> void run(Object service, Label feedback, String pending, Supplier<T> action, Consumer<T> done) {
        AccountTasks.run(service, feedback, pending, action, done);
    }
}
