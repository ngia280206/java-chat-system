package com.chatsystem.admin;

import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarThemeTest extends JavaFxTestSupport {
    @Test void datePickerHasJoinedButtonAndReadableWeekdayHeadings() throws Exception {
        onFx(() -> {
            DatePicker picker = new DatePicker(java.time.LocalDate.of(2026, 12, 8));
            Stage stage = new Stage();
            try {
                Scene scene = new Scene(new VBox(picker), 400, 220);
                scene.getStylesheets().add(getClass().getResource("/css/dark.css").toExternalForm());
                stage.setScene(scene); stage.show(); scene.getRoot().applyCss(); scene.getRoot().layout();
                Region editor = picker.getEditor(), arrow = (Region) picker.lookup(".arrow-button");
                assertEquals(0, editor.getBackground().getFills().get(0).getRadii().getTopRightHorizontalRadius(), .1);
                assertEquals(editor.getBoundsInParent().getMaxX(), arrow.getBoundsInParent().getMinX(), 1);
                picker.show();
                var popup = javafx.stage.Window.getWindows().stream().filter(w -> w != stage && w.isShowing()).findFirst().orElseThrow();
                popup.getScene().getRoot().applyCss();
                var headings = popup.getScene().getRoot().lookupAll(".day-name-cell");
                assertEquals(7, headings.size());
                for (var heading : headings) assertTrue(((Color) ((Labeled) heading).getTextFill()).getBrightness() > .65);
                picker.hide();
            } finally { stage.close(); }
            return null;
        });
    }
}
