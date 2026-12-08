package com.chatsystem.demo;

import com.chatsystem.admin.*;
import com.chatsystem.admin.navigation.AdminNavigator;
import com.chatsystem.shared.mock.*;
import com.chatsystem.shared.model.*;
import com.chatsystem.user.*;
import com.chatsystem.user.navigation.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class DemoWorkflowTest {
    @BeforeAll static void toolkit() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); started.countDown(); });
        assertTrue(started.await(15, TimeUnit.SECONDS));
    }
    @Test void existingScreensCompleteCreateConnectReplyTransferAndContinue() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> { walkthrough(); return null; });
        Platform.runLater(task); task.get(45, TimeUnit.SECONDS);
    }
    private void walkthrough() {
        var store = MockFixtures.createEntityDemoStore(); var presence = new DemoPresence(store);
        var admin = AdminApplicationContext.demo(store, "/relay-demo/admin");
        var customer = UserApplicationContext.demo(store, "/relay-demo/user");
        var first = UserApplicationContext.demo(store, "/relay-demo/user");
        var second = UserApplicationContext.demo(store, "/relay-demo/user");
        var stages = new ArrayList<Stage>(); var connections = new ArrayList<AutoCloseable>();
        connections.add(presence.attach(customer.session())); connections.add(presence.attach(first.session())); connections.add(presence.attach(second.session()));
        try {
            admin.auth().login("relay.admin@example.com", MockFixtures.DEMO_PASSWORD, false);
            customer.auth().login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
            first.auth().login("mia.tran@example.com", MockFixtures.DEMO_PASSWORD, false);
            second.auth().login("noah.wilson@example.com", MockFixtures.DEMO_PASSWORD, false);
            Stage adminStage = stage(stages), customerStage = stage(stages), firstStage = stage(stages), secondStage = stage(stages);
            var adminNav = new AdminNavigator(adminStage, admin); adminNav.start();
            var customerNav = new UserNavigator(customerStage, customer); customerNav.start();
            var firstNav = new UserNavigator(firstStage, first); firstNav.start();
            var secondNav = new UserNavigator(secondStage, second); secondNav.start();
            assertTrue(adminStage.getScene().getStylesheets().get(0).contains("relay-demo/admin"));
            assertTrue(customerStage.getScene().getStylesheets().get(0).contains("relay-demo/user"));
            assertNotNull(adminStage.getScene().lookup("#contentHost"));
            assertNotNull(customerStage.getScene().lookup("#identityChoice"));
            adminNav.showEntities(); Window editor = window("Organizational entities");
            assertEquals(Modality.WINDOW_MODAL, ((Stage) editor).getModality());
            ((TextField) editor.getScene().lookup("#entityNameField")).setText("Support");
            ((TextField) editor.getScene().lookup("#entityIdentifierField")).setText("support");
            ((Button) editor.getScene().lookup("#saveEntityButton")).fire();
            OrganizationalEntity entity = admin.entities().getEntities().get(0);
            for (long id : new long[]{2, 4}) {
                @SuppressWarnings("unchecked") ComboBox<UserAccount> choice = (ComboBox<UserAccount>) editor.getScene().lookup("#responderChoice");
                choice.getItems().stream().filter(u -> u.getId() == id).findFirst().ifPresent(choice::setValue);
                ((Button) editor.getScene().lookup("#addResponderButton")).fire();
            }
            assertEquals(2, admin.entities().getResponders().size()); editor.hide();
            duty(firstStage); duty(secondStage);
            ((ComboBox<?>) firstStage.getScene().lookup("#identityChoice")).getSelectionModel().select(1);
            ((ComboBox<?>) secondStage.getScene().lookup("#identityChoice")).getSelectionModel().select(1);
            assertEquals(0, customer.entities().scope().getEntityId());
            customerNav.quickConnect(); Window connect = window("Quick Connect");
            assertEquals(Modality.WINDOW_MODAL, ((Stage) connect).getModality());
            ((TextField) connect.getScene().lookup("#entitySearchField")).setText("support");
            ((ListView<?>) connect.getScene().lookup("#entityList")).getSelectionModel().selectFirst();
            button(connect, "Connect").fire();
            var conversation = customer.chat().getSelectedConversation(); assertNotNull(conversation);
            long id = conversation.getId(); send(customerStage, "Please help");
            assertTrue(first.chat().getConversations().contains(conversation));
            assertEntityRow(customerStage, id, "Support");
            assertEntityRow(firstStage, id, "Alex Morgan · Support");
            firstNav.navigate(ViewRequest.conversation(UserRoute.CHAT_PRIVATE, id));
            ((TextField) customerStage.getScene().lookup("#messageField")).setText("Customer's unsent draft");
            send(firstStage, "Mia here");
            assertEquals("Customer's unsent draft", ((TextField) customerStage.getScene().lookup("#messageField")).getText());
            assertSame(conversation, customer.chat().getSelectedConversation());
            assertNull(second.chat().getSelectedConversation());
            assertEquals(entity.getId(), customer.chat().getMessages(id).get(1).getOnBehalfOfEntityId());
            var cached = first.chat().getMessages(id);
            Platform.runLater(() -> button(window("Transfer conversation"), "OK").fire());
            ((Button) firstStage.getScene().lookup("#transferButton")).fire();
            assertEquals(4, conversation.getAssignedResponderId()); assertTrue(cached.isEmpty());
            secondNav.navigate(ViewRequest.conversation(UserRoute.CHAT_PRIVATE, id));
            assertEquals(2, second.chat().getMessages(id).size());
            assertEquals("Please help", second.chat().getMessages(id).get(0).getContent());
            send(secondStage, "Noah continuing"); assertEquals(3, customer.chat().getMessages(id).size());
            assertEquals(4, customer.chat().getMessages(id).get(2).getSenderId());
            ((Button) secondStage.getScene().lookup("#resolveButton")).fire();
            assertEquals("RESOLVED", conversation.getAssignmentStatus());
            assertTrue(secondStage.getScene().lookup("#sendButton").isDisabled());
            assertFalse(customerStage.getScene().lookup("#sendButton").isDisabled());
            assertTrue(((Label) customerStage.getScene().lookup("#presenceLabel")).getText().contains("Send a message to reopen"));
            send(customerStage, "Following up on the same request");
            assertSame(conversation, customer.chat().getSelectedConversation());
            assertEquals("ASSIGNED", conversation.getAssignmentStatus());
            assertEquals(2, conversation.getAssignedResponderId());
            assertEquals("Following up on the same request", first.chat().getMessages(id).get(3).getContent());
            assertTrue(second.chat().getMessages(id).isEmpty());
            customerNav.navigate(ViewRequest.of(UserRoute.MESSAGE_SEARCH));
            assertTrue(customer.chat().searchMessages(id, "Mia").size() == 1);
            first.close(); assertTrue(second.session().isAuthenticated());
        } finally {
            List.copyOf(Window.getWindows()).stream().filter(w -> w instanceof Stage).forEach(Window::hide);
            connections.forEach(c -> { try { c.close(); } catch (Exception error) { throw new AssertionError(error); } });
            customer.close(); first.close(); second.close(); admin.close();
        }
    }
    private static void assertEntityRow(Stage stage, long conversationId, String title) {
        var root = stage.getScene().getRoot();
        root.applyCss();
        root.layout();
        var row = root.lookup("#conversationList").lookupAll(".list-cell").stream()
                .filter(node -> node instanceof ListCell<?> cell
                        && cell.getItem() instanceof com.chatsystem.shared.model.Conversation conversation
                        && conversation.getId() == conversationId)
                .findFirst().orElseThrow();
        assertEquals(title, ((Label) row.lookup(".list-title")).getText());
        assertTrue(row.lookupAll(".tiny-muted").stream()
                .anyMatch(node -> node instanceof Label label && "Organization".equals(label.getText())));
    }
    private static Stage stage(List<Stage> stages) { Stage stage = new Stage(); stages.add(stage); return stage; }
    private static void duty(Stage stage) {
        stage.getScene().getRoot().lookupAll(".check-box").stream().filter(CheckBox.class::isInstance).map(CheckBox.class::cast)
                .filter(box -> box.getText().contains("Support")).findFirst().orElseThrow().fire();
    }
    private static void send(Stage stage, String text) {
        ((TextField) stage.getScene().lookup("#messageField")).setText(text);
        ((Button) stage.getScene().lookup("#sendButton")).fire();
    }
    private static Window window(String title) { return Window.getWindows().stream().filter(w -> w instanceof Stage stage && stage.getTitle().startsWith(title)).findFirst().orElseThrow(); }
    private static Button button(Window window, String text) { return window.getScene().getRoot().lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b -> text.equals(b.getText())).findFirst().orElseThrow(); }
}
