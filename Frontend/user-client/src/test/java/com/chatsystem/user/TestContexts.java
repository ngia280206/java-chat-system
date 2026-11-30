package com.chatsystem.user;

import com.chatsystem.shared.mock.*;
import com.chatsystem.shared.mock.service.*;
import com.chatsystem.shared.service.*;
import java.lang.reflect.*;
import java.util.concurrent.CompletableFuture;
import javafx.application.Platform;

public final class TestContexts {
    public static UserApplicationContext create() {
        var store = MockFixtures.createStore();
        var auth = new InMemoryAuthService(store);
        if (!Platform.isFxApplicationThread()) {
            return new UserApplicationContext(store, auth, new InMemoryProfileService(store, auth.getSession()));
        }
        return new UserApplicationContext(store, onUi(AuthService.class, auth),
                onUi(ProfileService.class, new InMemoryProfileService(store, auth.getSession())));
    }

    // In-memory services mutate observable fixture objects. UI worker calls must publish on FX.
    private static <T> T onUi(Class<T> type, T service) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (Platform.isFxApplicationThread()) return method.invoke(service, args);
            return CompletableFuture.supplyAsync(() -> {
                try { return method.invoke(service, args); }
                catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            }, Platform::runLater).join();
        }));
    }
}
