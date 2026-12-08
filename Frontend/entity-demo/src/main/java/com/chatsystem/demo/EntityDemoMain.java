package com.chatsystem.demo;

import com.chatsystem.admin.AdminApplicationContext;
import com.chatsystem.admin.navigation.AdminNavigator;
import com.chatsystem.shared.mock.*;
import com.chatsystem.user.UserApplicationContext;
import com.chatsystem.user.navigation.UserNavigator;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import java.util.*;

/** Explicit frontend development entry point. Never referenced by production launchers. */
public final class EntityDemoMain extends Application {
    private final MockDataStore store = MockFixtures.createEntityDemoStore();
    private final DemoPresence presence = new DemoPresence(store);
    private final Set<Stage> windows = new HashSet<>();
    @Override public void start(Stage launcher) {
        Label title = new Label("Relay · Frontend demo — shared mock data");
        Label instructions = new Label("Open independent windows below. In Admin → Users → Organizations, create an entity and add Mia and Noah.\nResponders enable On duty in their sidebar, then switch identity. Alex uses + New → Quick Connect.\nAll data resets on exit. Production launchers continue to use remote services.");
        instructions.setWrapText(true);
        VBox content = new VBox(12, title, instructions); content.setPadding(new Insets(20));
        Button admin = new Button("Open Admin"), customer = new Button("Open customer · Alex"), mia = new Button("Open responder · Mia"), noah = new Button("Open responder · Noah");
        admin.setOnAction(e -> openAdmin()); customer.setOnAction(e -> openUser("alex.morgan@example.com", "Customer · Alex"));
        mia.setOnAction(e -> openUser("mia.tran@example.com", "Responder · Mia")); noah.setOnAction(e -> openUser("noah.wilson@example.com", "Responder · Noah"));
        content.getChildren().addAll(admin, customer, mia, noah);
        title.getStyleClass().add("section-title");
        Scene scene = new Scene(content, 540, 365);
        scene.getStylesheets().add(getClass().getResource("/relay-demo/user/css/dark.css").toExternalForm());
        launcher.setTitle("Relay frontend development launcher"); launcher.setScene(scene);
        launcher.show(); openAdmin(); openUser("alex.morgan@example.com", "Customer · Alex");
        openUser("mia.tran@example.com", "Responder · Mia"); openUser("noah.wilson@example.com", "Responder · Noah");
    }
    private void openAdmin() {
        var context = AdminApplicationContext.demo(store, "/relay-demo/admin");
        var membership = presence.attach(context.session());
        var result = context.auth().login("relay.admin@example.com", MockFixtures.DEMO_PASSWORD, false);
        if (!result.isSuccess()) throw new IllegalStateException(result.errors().get(0).message());
        Stage stage = new Stage(); stage.setTitle("Admin · Frontend demo — shared mock data");
        var navigator = new AdminNavigator(stage, context); navigator.start();
        register(stage, () -> { navigator.close(); context.close(); }, membership); stage.show();
    }
    private void openUser(String email, String title) {
        var context = UserApplicationContext.demo(store, "/relay-demo/user");
        var membership = presence.attach(context.session());
        var result = context.auth().login(email, MockFixtures.DEMO_PASSWORD, false);
        if (!result.isSuccess()) throw new IllegalStateException(result.errors().get(0).message());
        Stage stage = new Stage(); stage.setTitle(title + " · Frontend demo — shared mock data");
        new UserNavigator(stage, context).start(); register(stage, context, membership); stage.show();
    }
    private void register(Stage stage, AutoCloseable context, AutoCloseable membership) {
        windows.add(stage);
        stage.setOnHidden(event -> {
            windows.remove(stage);
            try { membership.close(); context.close(); }
            catch (Exception error) { throw new IllegalStateException("Could not close demo context", error); }
        });
    }
    @Override public void stop() { List.copyOf(windows).forEach(Stage::close); }
    public static void main(String[] args) { launch(args); }
}
