package com.chatsystem.user;

import com.chatsystem.shared.mock.*;
import com.chatsystem.user.navigation.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntityUiTest extends JavaFxTestSupport {
    @Test void productionContextKeepsRemoteServicesAndNoEntityMockFallback() throws Exception {
        onFx(() -> {
        try (var context = new UserApplicationContext(new com.chatsystem.shared.network.ApiClient("localhost", 0))) {
            assertInstanceOf(com.chatsystem.shared.remote.RemoteAuthService.class, context.auth());
            assertInstanceOf(com.chatsystem.shared.remote.RemoteChatService.class, context.chat());
            assertInstanceOf(com.chatsystem.shared.remote.RemoteEntityService.class, context.entities());
        }
        });
    }
    @Test void openSearchResultsDisappearWhenAnotherWindowTransfersTheConversation() throws Exception {
        onFx(() -> {
            var store = MockFixtures.createEntityDemoStore();
            var adminAuth = new com.chatsystem.shared.mock.service.InMemoryAuthService(store);
            adminAuth.login("relay.admin@example.com", MockFixtures.DEMO_PASSWORD, false);
            var admin = new com.chatsystem.shared.mock.service.InMemoryEntityService(store, adminAuth.getSession(), new com.chatsystem.shared.session.IdentityScope());
            var customer = UserApplicationContext.demo(store); var responder = UserApplicationContext.demo(store);
            var otherWindow = UserApplicationContext.demo(store); var replacement = UserApplicationContext.demo(store);
            customer.auth().login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
            responder.auth().login("mia.tran@example.com", MockFixtures.DEMO_PASSWORD, false);
            otherWindow.auth().login("mia.tran@example.com", MockFixtures.DEMO_PASSWORD, false);
            replacement.auth().login("noah.wilson@example.com", MockFixtures.DEMO_PASSWORD, false);
            var entity = admin.save(0, "Support", "support", "", "", true).value().orElseThrow();
            admin.addResponder(entity.getId(), 2); admin.addResponder(entity.getId(), 4);
            store.getUsers().stream().filter(u -> u.getId() == 2 || u.getId() == 4).forEach(u -> u.setOnline(true));
            responder.entities().setDuty(entity.getId(), true); replacement.entities().setDuty(entity.getId(), true);
            responder.entities().scope().select(entity.getId()); otherWindow.entities().scope().select(entity.getId());
            var conversation = customer.entities().open(entity.getId()).value().orElseThrow();
            customer.chat().sendMessage(conversation.getId(), "Private request");
            var stage = new Stage();
            try {
                var nav = new UserNavigator(stage, responder); nav.start();
                nav.navigate(ViewRequest.conversation(UserRoute.MESSAGE_SEARCH, conversation.getId()));
                var results = (ListView<?>) stage.getScene().lookup("#resultList");
                assertEquals(1, results.getItems().size());
                assertTrue(otherWindow.entities().transfer(conversation.getId(), 4).isSuccess());
                assertTrue(results.getItems().isEmpty(), "An open search page must revoke cached message text");
            } finally { stage.close(); customer.close(); responder.close(); otherWindow.close(); replacement.close(); admin.close(); }
        });
    }
    @Test void reportDialogClearsPinnedMessageWhenAccessIsRevoked() throws Exception {
        onFx(() -> {
            var context = TestContexts.create();
            context.auth().login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
            var stage = new Stage();
            try {
                var nav = new UserNavigator(stage, context); nav.start();
                var message = context.chat().getMessages(MockFixtures.DIRECT_CONVERSATION_ID).get(0);
                var report = nav.showDialog("/fxml/dialogs/new-report.fxml", "Report", controller ->
                        ((com.chatsystem.user.controller.report.NewReportDialogController) controller).present(message));
                var choices = (ComboBox<?>) report.getScene().lookup("#messageChoice");
                assertNotNull(choices.getValue());
                // Removing membership is the same observable access loss produced by entity transfer.
                context.store().getMembers().stream().filter(m -> m.getConversationId() == message.getConversationId()
                        && m.getUserId() == MockFixtures.DEMO_USER_ID).forEach(m -> m.setLeftAt(java.time.Instant.now()));
                assertNull(choices.getValue());
                assertTrue(choices.getItems().stream().map(com.chatsystem.shared.model.Message.class::cast).noneMatch(m -> m.getConversationId() == message.getConversationId()));
                report.close();
            } finally { stage.close(); context.close(); }
        });
    }
    @Test void demoUsesExistingShellAndChatWhileSessionsStayIndependent() throws Exception {
        onFx(() -> {
            var store = MockFixtures.createEntityDemoStore();
            var first = UserApplicationContext.demo(store); var second = UserApplicationContext.demo(store);
            first.auth().login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
            second.auth().login("mia.tran@example.com", MockFixtures.DEMO_PASSWORD, false);
            var stage = new Stage();
            try {
                var nav = new UserNavigator(stage, first); nav.start();
                assertTrue(first.entities().isAvailable()); assertNotSame(first.session(), second.session());
                assertNotNull(stage.getScene().lookup("#identityChoice"));
                var dialog = nav.showDialog("/fxml/dialogs/new-conversation.fxml", "New conversation");
                assertTrue(dialog.getScene().lookup("#quickConnectButton").isVisible()); dialog.close();
                first.auth().logout(); assertTrue(second.session().isAuthenticated());
            } finally { stage.close(); first.close(); second.close(); }
        });
    }
}
