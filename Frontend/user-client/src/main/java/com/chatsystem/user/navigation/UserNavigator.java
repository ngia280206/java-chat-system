package com.chatsystem.user.navigation;

import com.chatsystem.user.UserApplicationContext;
import com.chatsystem.user.controller.UserShellController;
import com.chatsystem.user.controller.auth.LoginController;
import com.chatsystem.user.controller.auth.VerificationCodeController;
import com.chatsystem.user.controller.chat.*;
import com.chatsystem.user.controller.social.FriendsController;
import com.chatsystem.user.ui.FxmlViewLoader;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.Objects;
import java.util.Optional;

public final class UserNavigator {
    private final Stage stage;
    private final UserApplicationContext context;
    private final FxmlViewLoader views;
    private final ReadOnlyObjectWrapper<ViewRequest> currentRequest = new ReadOnlyObjectWrapper<>();
    private Parent shell;
    private FxmlViewLoader.LoadedView friendsPage;
    private ChatConversationController visibleChat;
    private UserShellController shellController;
    private Stage assistantStage;
    private String passwordResetEmail = "";
    private String loginEmail;
    private String loginMessage;
    private String assistantContext = "";
    private java.util.function.Consumer<String> assistantApply;

    public UserNavigator(Stage stage, UserApplicationContext context) {
        this.stage = Objects.requireNonNull(stage);
        this.context = Objects.requireNonNull(context);
        this.views = new FxmlViewLoader(context, this);
        context.entities().scope().entityIdProperty().addListener((o, a, b) -> {
            if (context.session().isAuthenticated() && shell != null) navigate(ViewRequest.of(UserRoute.CHAT_HOME));
        });
        context.session().authenticatedProperty().addListener((observable, before, authenticated) -> {
            if (!authenticated) {
                javafx.stage.Window.getWindows().stream().filter(window -> window instanceof Stage dialog && dialog.getOwner() == stage)
                        .toList().forEach(javafx.stage.Window::hide);
                if (assistantStage != null) assistantStage.close();
                assistantStage = null;
                assistantContext = "";
                assistantApply = null;
                visibleChat = null;
                shell = null;
                friendsPage = null;
                shellController = null;
            }
            navigate(ViewRequest.of(authenticated ? UserRoute.CHAT_HOME : UserRoute.LOGIN));
        });
    }

    public com.chatsystem.shared.service.EntityService entities() { return context.entities(); }
    public String stylesheet() { return views.resource("/css/dark.css").toExternalForm(); }
    public void quickConnect() { com.chatsystem.user.controller.chat.EntityDialogs.quickConnect(context.entities(), this, stage); }
    public void start() {
        navigate(ViewRequest.of(context.session().isAuthenticated() ? UserRoute.CHAT_HOME : UserRoute.LOGIN));
    }

    public ViewRequest currentRequest() { return currentRequest.get(); }
    public ReadOnlyObjectProperty<ViewRequest> currentRequestProperty() { return currentRequest.getReadOnlyProperty(); }
    public Optional<Stage> assistantStage() { return Optional.ofNullable(assistantStage); }
    public Stage showDialog(String path, String title) {
        return showDialog(path, title, ignored -> {});
    }
    public Stage showDialog(String path, String title, java.util.function.Consumer<Object> configure) {
        var loaded = views.load(path);
        configure.accept(loaded.controller());
        Stage dialog = new Stage(); dialog.initOwner(stage); dialog.setTitle(title); dialog.setResizable(false);
        Scene scene = new Scene(loaded.root()); scene.getStylesheets().add(views.resource("/css/dark.css").toExternalForm());
        dialog.setScene(scene); dialog.show(); return dialog;
    }
    public void showAssistant(long conversationId, String messageContext) {
        showAssistant(conversationId, messageContext, null);
    }

    public void showAssistant(long conversationId, String messageContext, java.util.function.Consumer<String> applyDraft) {
        assistantContext = messageContext == null ? "" : messageContext;
        assistantApply = applyDraft;
        navigate(ViewRequest.conversation(UserRoute.AI_ASSISTANT, conversationId));
    }

    public String passwordResetEmail() { return passwordResetEmail; }

    public void showVerification(String email) {
        passwordResetEmail = Objects.requireNonNull(email);
        navigate(ViewRequest.of(UserRoute.VERIFICATION_CODE));
    }

    public void showLogin(String email, String message) {
        loginEmail = Objects.requireNonNull(email);
        loginMessage = Objects.requireNonNull(message);
        navigate(ViewRequest.of(UserRoute.LOGIN));
    }

    public void openMessage(UserRoute route, long conversationId, long messageId) {
        navigate(ViewRequest.conversation(route, conversationId));
        if (visibleChat != null) visibleChat.focusMessage(messageId);
    }

    public void navigate(ViewRequest request) {
        if (request.route().profile() != UserRoute.WindowProfile.ASSISTANT) {
            if (assistantStage != null) assistantStage.close();
            assistantContext = ""; assistantApply = null;
        }
        if (request.route().profile() != UserRoute.WindowProfile.ASSISTANT) context.chat().clearSelection();
        visibleChat = null;
        Objects.requireNonNull(request);
        var profile = request.route().profile();
        if (profile != UserRoute.WindowProfile.AUTH && !context.session().isAuthenticated()) {
            throw new IllegalStateException("Authentication required for " + request.route());
        }
        if (profile == UserRoute.WindowProfile.ASSISTANT) {
            if (assistantStage == null) {
                assistantStage = new Stage();
                assistantStage.initOwner(stage);
                assistantStage.setTitle("RELAY AI assistant");
            }
            setScene(assistantStage, routeContent(request), profile);
            assistantStage.show();
            return;
        }
        if (profile == UserRoute.WindowProfile.SHELL) {
            if (shell == null) {
                var loaded = views.load("/fxml/shell/user-shell.fxml");
                shell = loaded.root();
                shellController = (UserShellController) loaded.controller();
            }
            if (request.route().sidebarRoute() == UserRoute.FRIENDS) {
                if (friendsPage == null) {
                    friendsPage = views.load("/fxml/views/friends.fxml");
                    shellController.show(request, friendsPage.root());
                }
                ((FriendsController) friendsPage.controller()).showTab(request.route());
                friendsPage.root().setUserData(request);
            } else {
                friendsPage = null;
                shellController.show(request, routeContent(request));
            }
            shellController.showSync(context.sync());
            if (stage.getScene() == null || stage.getScene().getRoot() != shell) setScene(stage, shell, profile);
        } else {
            setScene(stage, routeContent(request), profile);
        }
        // Materialize the shell scroll viewport before callers access the new page.
        stage.getScene().getRoot().applyCss();
        currentRequest.set(request);
    }

    private void setScene(Stage target, Parent root, UserRoute.WindowProfile profile) {
        Scene scene = new Scene(root, profile.width(), profile.height());
        scene.getStylesheets().add(views.resource("/css/dark.css").toExternalForm());
        target.setResizable(false);
        target.setScene(scene);
        target.sizeToScene();
    }

    /** Single replacement point for the FXML/controllers implemented in Tasks 7–11. */
    private Parent routeContent(ViewRequest request) {
        String authPath = switch (request.route()) {
            case LOGIN -> "login";
            case REGISTER -> "register";
            case FORGOT_PASSWORD -> "forgot-password";
            case VERIFICATION_CODE -> "verification-code";
            case RESET_PASSWORD -> "reset-password";
            default -> null;
        };
        if (authPath != null) {
            var loaded = views.load("/fxml/auth/" + authPath + ".fxml");
            if (loaded.controller() instanceof LoginController login && loginMessage != null) {
                login.present(loginEmail, loginMessage);
                loginEmail = null;
                loginMessage = null;
            }
            if (loaded.controller() instanceof VerificationCodeController verification && !passwordResetEmail.isBlank())
                verification.present(passwordResetEmail);
            if (request.route() == UserRoute.LOGIN) passwordResetEmail = "";
            loaded.root().setUserData(request);
            return loaded.root();
        }
        String viewPath = switch (request.route()) {
            case CHAT_HOME -> "chat-home";
            case CHAT_PRIVATE -> "chat-private";
            case CHAT_GROUP -> "chat-group";
            case MESSAGE_SEARCH -> "message-search";
            case GROUP_MANAGEMENT -> "group-management";
            case GROUP_DETAILS -> "group-details";
            case GROUP_INVITATIONS -> "group-invitations";
            case PROFILE -> "profile";
            case SETTINGS -> "settings";
            case CHANGE_PASSWORD -> "change-password";
            case SPAM_REPORTS -> "spam-reports";
            case REPORT_DETAIL -> "report-detail";
            default -> null;
        };
        if (request.route() == UserRoute.AI_ASSISTANT) {
            var loaded = views.load("/fxml/dialogs/ai-assistant-popup.fxml");
            ((AiAssistantPopupController) loaded.controller()).present(request.entityId().orElseThrow().value(), assistantContext, assistantApply);
            assistantContext = "";
            assistantApply = null;
            loaded.root().setUserData(request);
            return loaded.root();
        }
        if (viewPath != null) {
            var loaded = views.load("/fxml/views/" + viewPath + ".fxml");
            long id = request.entityId().map(ViewRequest.EntityId::value).orElse(0L);
            if (loaded.controller() instanceof ChatConversationController controller) {
                visibleChat = controller;
                controller.present(id);
            }
            if (loaded.controller() instanceof MessageSearchController controller) controller.present(id);
            if (loaded.controller() instanceof com.chatsystem.user.controller.group.GroupDetailsController controller) controller.present(id);
            if (loaded.controller() instanceof com.chatsystem.user.controller.report.ReportDetailController controller) controller.present(id);
            loaded.root().setUserData(request);
            return loaded.root();
        }
        Label title = new Label(request.route().title());
        title.getStyleClass().add("page-title");
        StackPane content = new StackPane(title);
        content.getStyleClass().add("app-root");
        content.setUserData(request);
        return content;
    }
}
