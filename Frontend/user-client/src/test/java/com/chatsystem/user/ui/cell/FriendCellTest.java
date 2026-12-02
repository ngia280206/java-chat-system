package com.chatsystem.user.ui.cell;

import com.chatsystem.shared.model.UserAccount;
import com.chatsystem.shared.model.status.UserStatus;
import com.chatsystem.user.JavaFxTestSupport;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class FriendCellTest extends JavaFxTestSupport {
    @Test void presenceAndProfileUpdatesPreserveActionButtonsAndReusedCellsTargetCurrentUser() throws Exception {
        onFx(() -> {
            var messages = new ArrayList<UserAccount>();
            var cell = new FriendCell(messages::add, user -> {});
            var first = user(1, "First");
            cell.updateItem(first, false);
            HBox row = (HBox) cell.getGraphic();
            Button message = (Button) row.getChildren().get(3);
            first.setOnline(true);
            first.updateProfile("Renamed", first.getUsername(), "");
            cell.updateItem(first, false);
            assertSame(row, cell.getGraphic());
            assertSame(message, row.getChildren().get(3));
            assertEquals("Renamed", ((Label) row.getChildren().get(0)).getText());
            assertEquals("Online", ((Label) row.getChildren().get(2)).getText());
            message.fire();
            cell.updateItem(null, true);
            assertNull(cell.getGraphic());
            message.fire();
            assertEquals(java.util.List.of(first), messages);
            var second = user(2, "Second");
            cell.updateItem(second, false);
            assertSame(row, cell.getGraphic());
            message.fire();
            assertEquals(java.util.List.of(first, second), messages);
        });
    }

    private UserAccount user(long id, String name) {
        return new UserAccount(id, "user" + id + "@example.com", name, "user" + id,
                "", UserStatus.ACTIVE, Instant.parse("2026-01-01T00:00:00Z"));
    }
}
