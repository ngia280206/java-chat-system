package com.chatsystem.admin;

import com.chatsystem.shared.mock.*;
import com.chatsystem.admin.navigation.AdminNavigator;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntityAdminUiTest extends JavaFxTestSupport {
    @Test void productionContextKeepsRemoteServicesAndNoEntityMockFallback() throws Exception {
        onFx(() -> {
        try (var context = new AdminApplicationContext(new com.chatsystem.shared.network.ApiClient("localhost", 0))) {
            assertInstanceOf(com.chatsystem.shared.remote.RemoteAuthService.class, context.auth());
            assertInstanceOf(com.chatsystem.shared.remote.RemoteAdminService.class, context.admin());
            assertInstanceOf(com.chatsystem.shared.remote.RemoteEntityService.class, context.entities());
        }
            return null;
        });
    }
    @Test void closingNavigatorDisposesTheActiveUsersScreen() throws Exception {
        onFx(() -> {
            var store = MockFixtures.createEntityDemoStore();
            var context = AdminApplicationContext.demo(store);
            context.auth().login("relay.admin@example.com", MockFixtures.DEMO_PASSWORD, false);
            var stage = new Stage();
            try {
                var nav = new AdminNavigator(stage, context); nav.start();
                nav.navigate(com.chatsystem.admin.navigation.ViewRequest.of(com.chatsystem.admin.navigation.AdminRoute.USERS));
                ((javafx.scene.control.TextField) stage.getScene().lookup("#searchField")).setText("Late User");
                var rows = ((javafx.scene.control.ListView<?>) stage.getScene().lookup("#userList")).getItems();
                assertTrue(rows.isEmpty()); nav.close(); context.close();
                var other = new com.chatsystem.shared.mock.service.InMemoryAdminService(store);
                assertTrue(other.createUser("Late User", "lateuser", "late@example.com", "", null, "Not specified").isSuccess());
                assertTrue(rows.isEmpty()); other.close();
            } finally { stage.close(); context.close(); }
            return null;
        });
    }
    @Test void demoAdminUsesExistingShellAndEntityMembershipEditor() throws Exception {
        onFx(() -> {
            var context = AdminApplicationContext.demo(MockFixtures.createEntityDemoStore());
            assertTrue(context.auth().login("relay.admin@example.com", MockFixtures.DEMO_PASSWORD, false).isSuccess());
            var stage = new Stage();
            try {
                var navigator = new AdminNavigator(stage, context); navigator.start();
                navigator.showEntities();
                var editor = javafx.stage.Window.getWindows().stream().filter(w -> w != stage && w.isShowing()).findFirst().orElseThrow();
                assertEquals(javafx.stage.Modality.WINDOW_MODAL, ((Stage) editor).getModality());
                assertNotNull(editor.getScene().lookup("#entityNameField"));
                assertNotNull(editor.getScene().lookup("#responderList"));
                editor.hide();
            } finally { stage.close(); context.close(); }
            return null;
        });
    }
}
