package com.chatsystem.demo;

import com.chatsystem.shared.mock.*;
import com.chatsystem.shared.mock.service.InMemoryAuthService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DemoPresenceTest {
    @Test void closingOneWindowKeepsAnotherSessionOfTheSameUserOnline() throws Exception {
        var store = MockFixtures.createEntityDemoStore();
        var presence = new DemoPresence(store);
        var first = new InMemoryAuthService(store); var second = new InMemoryAuthService(store);
        var firstWindow = presence.attach(first.getSession()); var secondWindow = presence.attach(second.getSession());
        first.login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
        second.login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
        assertTrue(first.getSession().getCurrentUser().isOnline());
        firstWindow.close(); first.logout();
        assertTrue(second.getSession().getCurrentUser().isOnline());
        secondWindow.close();
        assertFalse(second.getSession().getCurrentUser().isOnline());
    }
}
