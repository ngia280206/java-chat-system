package com.chatsystem.user;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import com.chatsystem.shared.model.Conversation;
import com.chatsystem.shared.model.FriendRequest;
import com.chatsystem.shared.model.Message;
import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.network.ApiClient;
import com.chatsystem.shared.protocol.ApiRequest;
import com.chatsystem.user.navigation.*;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.*;

/** Opt-in test: use an isolated, freshly seeded DB; this test commits social/chat data. */
@EnabledIfEnvironmentVariable(named = "CHAT_SOCIAL_ACCEPTANCE_PORT", matches = "[0-9]+")
class LiveSocialChatAcceptanceTest extends JavaFxTestSupport {
    private final int port = Integer.parseInt(System.getenv("CHAT_SOCIAL_ACCEPTANCE_PORT"));
    private final String marker = "Frontend " + UUID.randomUUID();

    private record Client(UserApplicationContext context, Stage stage, UserNavigator nav) { }

    private Client open(String email) throws Exception {
        Client client = onFx(() -> {
            UserApplicationContext context = new UserApplicationContext(new ApiClient("localhost", port));
            Stage stage = new Stage();
            UserNavigator nav = new UserNavigator(stage, context);
            nav.start(); stage.show();
            ((TextField) stage.getScene().lookup("#emailField")).setText(email);
            ((PasswordField) stage.getScene().lookup("#passwordField")).setText("DemoPass123!");
            fireAndAwait((Button) stage.getScene().lookup("#submitButton"));
            assertTrue(context.session().isAuthenticated());
            return new Client(context, stage, nav);
        });
        await(() -> client.context().social().getDiscoverableUsers().size() >= 3);
        return client;
    }

    private void close(Client client) throws Exception {
        if (client == null) return;
        onFx(() -> { client.context().close(); client.stage().close(); });
    }

    @Test void twoWindowsSynchronizeFriendshipsMessagesGroupsAndReopenFromPostgres() throws Exception {
        Client a = null;
        Client b = null;
        Client reopened = null;
        try {
            a = open("alex.morgan@example.com");
            b = open("sarah.connor@example.com");
            Client first = a;
            Client second = b;
            long aid = onFx(() -> first.context().session().getCurrentUser().getId());
            long bid = onFx(() -> second.context().session().getCurrentUser().getId());
            await(() -> first.context().social().findUser(bid).map(UserAccount::isOnline).orElse(false));

            onFx(() -> {
                first.nav().navigate(ViewRequest.of(UserRoute.FRIENDS));
                button(first.stage(), "openAddFriendButton").fire();
                Window dialog = dialog(first.stage());
                ((TextField) node(dialog, "findUserField")).setText("@sarah.connor");
                ListView<UserAccount> people = list(dialog, "resultsList");
                assertEquals(1, people.getItems().size());
                people.getSelectionModel().selectFirst();
                button(dialog, "submitAddFriendButton").fire();
            });
            await(() -> second.context().social().getIncomingRequests().stream().anyMatch(request -> request.getSenderId() == aid));
            onFx(() -> {
                dialog(first.stage()).hide();
                second.nav().navigate(ViewRequest.of(UserRoute.FRIEND_REQUESTS));
                ((TextField) node(second.stage(), "requestSearchField")).setText("Alex Morgan");
                ListView<FriendRequest> requests = list(second.stage(), "incomingList");
                assertEquals(1, requests.getItems().size());
                requests.getSelectionModel().selectFirst();
                button(second.stage(), "acceptButton").fire();
            });
            await(() -> first.context().social().getFriends().stream().anyMatch(user -> user.getId() == bid));
            await(() -> second.context().social().getFriends().stream().anyMatch(user -> user.getId() == aid));

            onFx(() -> {
                first.nav().navigate(ViewRequest.of(UserRoute.FRIENDS));
                ((CheckBox) node(first.stage(), "onlineOnly")).setSelected(true);
                ((TextField) node(first.stage(), "friendSearchField")).setText("sarah");
                ListView<UserAccount> friends = list(first.stage(), "friendList");
                assertEquals(1, friends.getItems().size());
                friends.getSelectionModel().selectFirst();
                button(first.stage(), "messageFriendButton").fire();
            });
            await(() -> first.nav().currentRequest().route() == UserRoute.CHAT_PRIVATE
                    && first.context().chat().getSelectedConversation() != null);
            long conversationId = onFx(() -> first.context().chat().getSelectedConversation().getId());
            await(() -> second.context().chat().getConversations().stream().anyMatch(conversation -> conversation.getId() == conversationId));

            onFx(() -> {
                ((TextField) node(first.stage(), "messageField")).setText(marker);
                button(first.stage(), "sendButton").fire();
            });
            await(() -> second.context().chat().getMessages(conversationId).stream().anyMatch(message -> message.getContent().equals(marker)));
            assertTrue(onFx(() -> second.context().chat().isUnread(conversationId)));
            onFx(() -> second.nav().navigate(ViewRequest.conversation(UserRoute.CHAT_PRIVATE, conversationId)));
            await(() -> second.context().chat().getSelectedConversation() != null && second.context().chat().getUnreadCount() == 0);
            onFx(() -> {
                assertEquals("Alex Morgan", ((Label) node(second.stage(), "conversationTitle")).getText());
                assertEquals("Online", ((Label) node(second.stage(), "presenceLabel")).getText());
                second.stage().getScene().getRoot().applyCss(); second.stage().getScene().getRoot().layout();
                assertTrue(second.stage().getScene().getRoot().lookupAll(".message-sender").stream()
                        .map(Label.class::cast).anyMatch(label -> label.getText().equals("Alex Morgan")));
                ((TextField) node(second.stage(), "messageField")).setText("Reply " + marker);
                button(second.stage(), "sendButton").fire();
            });
            await(() -> first.context().chat().getMessages(conversationId).stream().anyMatch(message -> message.getContent().equals("Reply " + marker)));

            onFx(() -> {
                first.nav().navigate(ViewRequest.of(UserRoute.FRIENDS));
                ListView<UserAccount> friends = list(first.stage(), "friendList");
                friends.getSelectionModel().select(friends.getItems().stream().filter(user -> user.getId() == bid).findFirst().orElseThrow());
                button(first.stage(), "createGroupButton").fire();
                Window dialog = dialog(first.stage());
                ((TextField) node(dialog, "groupNameField")).setText(marker);
                ((TextArea) node(dialog, "descriptionField")).setText("Mô tả lưu từ giao diện");
                button(dialog, "submitCreateGroupButton").fire();
            });
            await(() -> first.nav().currentRequest().route() == UserRoute.CHAT_GROUP && first.context().chat().getSelectedConversation() != null);
            long groupId = onFx(() -> first.context().chat().getSelectedConversation().getId());
            await(() -> second.context().groups().getGroups().stream().anyMatch(group -> group.getId() == groupId));
            onFx(() -> second.nav().navigate(ViewRequest.conversation(UserRoute.GROUP_DETAILS, groupId)));
            await(() -> second.context().groups().getMembers(groupId).size() == 2);
            onFx(() -> {
                assertEquals("Mô tả lưu từ giao diện", ((TextArea) node(second.stage(), "descriptionField")).getText());
                assertEquals(java.util.Set.of(aid, bid), second.context().groups().getMembers(groupId).stream()
                        .map(com.chatsystem.shared.model.ConversationMember::getUserId).collect(java.util.stream.Collectors.toSet()));
                second.stage().getScene().getRoot().applyCss(); second.stage().getScene().getRoot().layout();
                assertEquals(java.util.Set.of("ADMIN", "MEMBER"), second.stage().getScene().getRoot().lookupAll(".group-member-role").stream()
                        .map(Label.class::cast).map(Label::getText).collect(java.util.stream.Collectors.toSet()));
                snapshot(second.stage(), "issue25-group.png");
            });

            onFx(() -> {
                second.nav().navigate(ViewRequest.of(UserRoute.FRIENDS));
                ListView<UserAccount> friends = list(second.stage(), "friendList");
                friends.getSelectionModel().selectFirst();
                button(second.stage(), "blockUserButton").fire(); button(second.stage(), "confirmSocialButton").fire();
            });
            await(() -> first.context().social().getDiscoverableUsers().stream().noneMatch(user -> user.getId() == bid));
            assertFalse(first.context().chat().sendMessage(conversationId, "Blocked").isSuccess());
            onFx(() -> {
                second.nav().navigate(ViewRequest.of(UserRoute.BLOCKED_USERS));
                ListView<UserAccount> blocked = list(second.stage(), "blockedList"); blocked.getSelectionModel().selectFirst();
                button(second.stage(), "unblockButton").fire(); button(second.stage(), "confirmUnblockButton").fire();
            });
            await(() -> first.context().social().getDiscoverableUsers().stream().anyMatch(user -> user.getId() == bid));
            close(second); b = null;
            await(() -> first.context().social().findUser(bid).map(user -> !user.isOnline()).orElse(false));

            for (int index = 0; index < 205; index++) {
                var sent = first.context().chat().sendMessage(conversationId, marker + " offline " + index);
                assertTrue(sent.isSuccess(), () -> sent.errors().toString());
            }
            reopened = open("sarah.connor@example.com");
            Client restored = reopened;
            await(() -> restored.context().chat().getMessages(conversationId).stream()
                    .filter(message -> message.getContent().startsWith(marker + " offline ")).count() == 205);
            onFx(() -> restored.nav().navigate(ViewRequest.conversation(UserRoute.CHAT_PRIVATE, conversationId)));
            await(() -> restored.context().chat().getSelectedConversation() != null && !node(restored.stage(), "feedbackLabel").isDisabled());
            onFx(() -> {
                List<Message> history = List.copyOf(restored.context().chat().getMessages(conversationId));
                assertEquals(history.size(), history.stream().map(Message::getId).distinct().count());
                snapshot(restored.stage(), "issue25-chat.png");
            });

            var auth = (com.chatsystem.shared.remote.RemoteAuthService) first.context().auth();
            new ApiClient("localhost", port).send(new ApiRequest(UUID.randomUUID().toString(), "LOGOUT", auth.getToken(), java.util.Map.of()));
            await(() -> !first.context().session().isAuthenticated() && first.nav().currentRequest().route() == UserRoute.LOGIN);
            assertTrue(onFx(() -> first.context().chat().getConversations().isEmpty()));
            assertTrue(onFx(() -> first.context().social().getFriends().isEmpty()));
        } finally {
            close(reopened); close(b); close(a);
            onFx(() -> Window.getWindows().stream().filter(Window::isShowing).toList().forEach(Window::hide));
        }
    }

    private static Node node(Window window, String id) { return java.util.Objects.requireNonNull(window.getScene().lookup("#" + id), id); }
    private static Button button(Window window, String id) { return (Button) node(window, id); }
    @SuppressWarnings("unchecked") private static <T> ListView<T> list(Window window, String id) { return (ListView<T>) node(window, id); }
    private static Window dialog(Stage owner) {
        return Window.getWindows().stream().filter(window -> window instanceof Stage stage && stage.getOwner() == owner && window.isShowing()).findFirst().orElseThrow();
    }
    private static void await(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (System.nanoTime() < deadline) {
            if (onFx(condition::getAsBoolean)) return;
            Thread.sleep(25);
        }
        fail("Timed out waiting for frontend synchronization");
    }
    private static void snapshot(Stage stage, String filename) {
        try {
            var image = stage.getScene().snapshot(null);
            int width = (int) image.getWidth(), height = (int) image.getHeight();
            int[] pixels = new int[width * height];
            image.getPixelReader().getPixels(0, 0, width, height, javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, width);
            var bitmap = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            bitmap.setRGB(0, 0, width, height, pixels, 0, width);
            Path path = Path.of("build", "reports", "issue25", filename);
            Files.createDirectories(path.getParent());
            javax.imageio.ImageIO.write(bitmap, "png", path.toFile());
        } catch (Exception e) { throw new AssertionError(e); }
    }
}
