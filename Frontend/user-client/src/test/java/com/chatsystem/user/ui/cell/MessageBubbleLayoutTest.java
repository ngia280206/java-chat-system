package com.chatsystem.user.ui.cell;

import com.chatsystem.shared.model.Message;
import com.chatsystem.user.JavaFxTestSupport;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollBar;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class MessageBubbleLayoutTest extends JavaFxTestSupport {
    @Test void adjacentIncomingAndOutgoingMessagesKeepSeparateContentBounds() throws Exception {
        onFx(() -> {
            try (var view = new View(420, "message-list")) {
                view.show("Incoming\n" + "wrapped content ".repeat(20));
                view.list.getItems().add(new Message(2, 10, 1, 2,
                        "Outgoing\nSecond line\n" + "more words ".repeat(15), Instant.parse("2026-01-01T00:01:00Z")));
                view.layout();
                var cells = view.list.lookupAll(".list-cell").stream().filter(MessageBubble.class::isInstance)
                        .map(MessageBubble.class::cast).filter(c -> !c.isEmpty())
                        .sorted(java.util.Comparator.comparingDouble(c -> c.localToScene(c.getBoundsInLocal()).getMinY())).toList();
                assertEquals(2, cells.size());
                assertNotNull(cells.get(0).lookup(".message-theirs"));
                assertNotNull(cells.get(1).lookup(".message-mine"));
                var first = cells.get(0).getGraphic();
                var second = cells.get(1).getGraphic();
                assertTrue(first.localToScene(first.getBoundsInLocal()).getMaxY()
                        <= second.localToScene(second.getBoundsInLocal()).getMinY(), "Adjacent bubbles must not overlap");
                for (var cell : cells) {
                    Label text = (Label) cell.lookup(".message-text");
                    Label time = (Label) cell.lookup(".message-time");
                    assertTrue(text.getHeight() >= text.prefHeight(text.getWidth()) - 1);
                    assertTrue(text.getBoundsInParent().getMaxY() <= time.getBoundsInParent().getMinY());
                }
            }
        });
    }

    @Test void longSearchResultsExpandWithoutClippingOrOverlappingTheirTimestamp() throws Exception {
        onFx(() -> {
            try (var view = new View(420, "directory-list")) {
                view.show("A long search result with wrapped words. ".repeat(12) + "\nSecond line\nThird line");
                var cell = view.cell();
                Region row = (Region) cell.getGraphic();
                assertTrue(cell.getHeight() >= row.prefHeight(row.getWidth()) + cell.getInsets().getTop()
                        + cell.getInsets().getBottom() - 1, "Result cell must accommodate its complete message bubble");
                assertTextFits(view);
            }
        });
    }

    @Test void narrowBubblesFitTheCellAndReflowWhenWidthChanges() throws Exception {
        onFx(() -> {
            try (var view = new View(180, "message-list")) {
                view.show("A narrow message\n" + "unbroken".repeat(25));
                var cell = view.cell();
                Region row = (Region) cell.getGraphic();
                assertTrue(row.getBoundsInParent().getMaxX() <= cell.getWidth() - cell.getInsets().getRight() + 1,
                        "Message must fit the actual cell content width");
                assertTextFits(view);
                double narrowHeight = cell.getHeight();
                view.stage.getScene().getRoot().resize(640, 700);
                view.layout();
                assertTextFits(view);
                assertTrue(view.cell().getHeight() < narrowHeight, "Widening the list must recompute wrapped height");
                assertTrue(view.list.lookupAll(".scroll-bar").stream().map(ScrollBar.class::cast)
                        .filter(bar -> bar.getOrientation() == javafx.geometry.Orientation.HORIZONTAL)
                        .noneMatch(Node::isVisible));
            }
        });
    }

    @Test void hideMessageContextMenuHasReadableDarkThemeContrast() throws Exception {
        onFx(() -> {
            try (var view = new View(420, "message-list")) {
                view.show("A message to hide");
                var menu = view.cell().getContextMenu();
                try {
                    menu.show(view.cell(), Side.BOTTOM, 0, 0);
                    menu.getScene().getRoot().applyCss();
                    Region surface = (Region) menu.getSkin().getNode();
                    Label label = surface.lookupAll(".label").stream().filter(Label.class::isInstance)
                            .map(Label.class::cast).filter(l -> l.getText().equals("Hide Message")).findFirst().orElseThrow();
                    var paint = surface.getBackground().getFills().get(0).getFill();
                    var backgrounds = paint instanceof Color color ? java.util.List.of(color)
                            : ((javafx.scene.paint.LinearGradient) paint).getStops().stream().map(s -> s.getColor()).toList();
                    assertTrue(backgrounds.stream().allMatch(background -> contrast((Color) label.getTextFill(), background) >= 4.5),
                            "Hide-message popup text must have at least 4.5:1 contrast");
                } finally { menu.hide(); }
            }
        });
    }

    private static void assertTextFits(View view) {
        var cell = view.cell();
        Label text = (Label) cell.lookup(".message-text");
        Label time = (Label) cell.lookup(".message-time");
        assertTrue(text.getHeight() >= text.prefHeight(text.getWidth()) - 1, "Wrapped text must not be vertically squeezed");
        assertTrue(text.getBoundsInParent().getMaxY() <= time.getBoundsInParent().getMinY(), "Text and timestamp must not overlap");
    }

    private static double contrast(Color a, Color b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
    }
    private static double luminance(Color color) {
        return .2126 * linear(color.getRed()) + .7152 * linear(color.getGreen()) + .0722 * linear(color.getBlue());
    }
    private static double linear(double v) { return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }

    private static final class View implements AutoCloseable {
        final Stage stage = new Stage();
        final ListView<Message> list = new ListView<>();
        View(double width, String style) {
            list.getStyleClass().add(style);
            list.setCellFactory(ignored -> new MessageBubble(1, id -> "Sender", message -> {}, null));
            Scene scene = new Scene(new StackPane(list), width, 700);
            scene.getStylesheets().add(getClass().getResource("/css/dark.css").toExternalForm());
            stage.setScene(scene);
        }
        void show(String content) {
            list.getItems().setAll(new Message(1, 10, 2, 1, content, Instant.parse("2026-01-01T00:00:00Z")));
            stage.show(); layout();
        }
        void layout() { stage.getScene().getRoot().applyCss(); stage.getScene().getRoot().layout(); }
        MessageBubble cell() {
            return list.lookupAll(".list-cell").stream().filter(MessageBubble.class::isInstance)
                    .map(MessageBubble.class::cast).filter(c -> !c.isEmpty()).findFirst().orElseThrow();
        }
        @Override public void close() { stage.close(); }
    }
}
