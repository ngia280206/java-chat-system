package com.chatsystem.demo;

import com.chatsystem.shared.mock.MockDataStore;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.session.UserSession;
import javafx.beans.value.ChangeListener;
import java.util.*;

/** Demo window presence only. Last session departure marks an account offline. */
public final class DemoPresence {
    private final MockDataStore store;
    private final Map<Long, Integer> windows = new HashMap<>();
    public DemoPresence(MockDataStore store) { this.store = store; }
    public AutoCloseable attach(UserSession session) {
        ChangeListener<UserAccount> changes = (o, before, after) -> { remove(before); add(after); };
        session.currentUserProperty().addListener(changes); add(session.getCurrentUser());
        return new AutoCloseable() {
            private boolean closed;
            @Override public void close() {
                if (closed) return; closed = true;
                session.currentUserProperty().removeListener(changes); remove(session.getCurrentUser());
            }
        };
    }
    private void add(UserAccount user) {
        if (user == null) return;
        windows.merge(user.getId(), 1, Integer::sum); publish(user.getId());
    }
    private void remove(UserAccount user) {
        if (user == null) return;
        windows.computeIfPresent(user.getId(), (id, count) -> count <= 1 ? null : count - 1); publish(user.getId());
    }
    private void publish(long id) { store.getUsers().stream().filter(u -> u.getId() == id).forEach(u -> u.setOnline(windows.containsKey(id))); }
}
