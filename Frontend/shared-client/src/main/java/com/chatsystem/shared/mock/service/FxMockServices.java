package com.chatsystem.shared.mock.service;

import javafx.application.Platform;
import java.lang.reflect.*;
import java.util.concurrent.CompletableFuture;

/** Explicit demo only: account task helpers run on workers; observable mock mutations run on FX. */
public final class FxMockServices {
    private FxMockServices() { }
    public static <T> T onFx(Class<T> type, T service) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (Platform.isFxApplicationThread()) return invoke(service, method, args);
            return CompletableFuture.supplyAsync(() -> invoke(service, method, args), Platform::runLater).join();
        }));
    }
    private static Object invoke(Object service, Method method, Object[] args) {
        try { return method.invoke(service, args); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException(error.getCause() == null ? error : error.getCause()); }
    }
}
