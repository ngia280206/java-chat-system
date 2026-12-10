package com.chatsystem.user;

import com.chatsystem.shared.mock.MockFixtures;
import com.chatsystem.user.navigation.UserNavigator;
import javafx.scene.control.ComboBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PersonnelSidebarTest extends JavaFxTestSupport {
    @Test void personnelSelectorSitsDirectlyBelowTheBrand() throws Exception {
        onFx(() -> {
            var context = UserApplicationContext.demo(MockFixtures.createEntityDemoStore());
            context.auth().login(MockFixtures.DEMO_EMAIL, MockFixtures.DEMO_PASSWORD, false);
            Stage stage = new Stage();
            try {
                new UserNavigator(stage, context).start(); stage.show();
                var root = stage.getScene().getRoot(); root.applyCss(); root.layout();
                var choice = (ComboBox<?>) root.lookup("#identityChoice");
                assertEquals("Personnel", choice.getValue().toString());
                var brand = root.lookup(".brand-badge");
                double gap = choice.localToScene(choice.getBoundsInLocal()).getMinY() - brand.localToScene(brand.getBoundsInLocal()).getMaxY();
                assertTrue(gap <= 16, "Selector should use the leftover space immediately below the brand: " + gap);
            } finally { stage.close(); context.close(); }
        });
    }
}
