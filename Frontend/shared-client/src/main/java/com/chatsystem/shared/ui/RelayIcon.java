package com.chatsystem.shared.ui;

import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

/** Line icons sized for JavaFX button graphics. The button text provides the accessible name. */
public final class RelayIcon extends StackPane {
    public enum Symbol {
        CHAT("M2 3 H16 V13 H7 L3 16 V13 H2 Z M5 7 H13 M5 10 H10"),
        PERSON("M12 6 A3 3 0 1 1 6 6 A3 3 0 1 1 12 6 M3 16 V15 A6 6 0 0 1 15 15 V16"),
        PEOPLE("M7 6 A2.5 2.5 0 1 1 2 6 A2.5 2.5 0 1 1 7 6 M1 15 V14 A3.5 3.5 0 0 1 8 14 V15 M16 6 A2.5 2.5 0 1 1 11 6 A2.5 2.5 0 1 1 16 6 M10 15 V14 A3.5 3.5 0 0 1 17 14 V15"),
        GROUP("M10 6 A3 3 0 1 1 4 6 A3 3 0 1 1 10 6 M1 16 V15 A6 6 0 0 1 13 15 V16 M13 3 A3 3 0 0 1 13 9 M13 11 A5 5 0 0 1 17 16"),
        ADD_PERSON("M10 6 A3 3 0 1 1 4 6 A3 3 0 1 1 10 6 M1 16 V15 A6 6 0 0 1 13 15 V16 M15 4 V10 M12 7 H18"),
        FLAG("M3 17 V2 M3 3 C7 0 11 7 16 3 V11 C11 15 7 8 3 11"),
        SETTINGS("M2 4 H16 M2 9 H16 M2 14 H16 M5 2 V6 M12 7 V11 M7 12 V16"),
        HELP("M17 9 A8 8 0 1 1 1 9 A8 8 0 1 1 17 9 M6.5 6.5 A2.5 2.5 0 1 1 10.5 8.5 Q9 9.5 9 11 M9 13.5 V13.6"),
        OVERVIEW("M2 2 H8 V8 H2 Z M10 2 H16 V8 H10 Z M2 10 H8 V16 H2 Z M10 10 H16 V16 H10 Z"),
        CHART("M2 2 V16 H16 M5 13 V9 M9 13 V5 M13 13 V7"),
        WARNING("M9 2 L17 16 H1 Z M9 7 V10.5 M9 13 V13.1"),
        SIGN_OUT("M8 2 H2 V16 H8 M7 9 H17 M13 5 L17 9 L13 13"),
        SEARCH("M13 7.5 A5.5 5.5 0 1 1 2 7.5 A5.5 5.5 0 1 1 13 7.5 M11.5 11.5 L16 16"),
        PLUS("M2 9 H16 M9 2 V16"),
        SEND("M1 8 L17 1 L13 17 L9 10 Z M9 10 L17 1"),
        INFO("M17 9 A8 8 0 1 1 1 9 A8 8 0 1 1 17 9 M9 8 V13 M9 5 V5.1"),
        SPARKLE("M8 2 Q9 7 14 8 Q9 9 8 14 Q7 9 2 8 Q7 7 8 2 Z M14 12 Q14 14 17 15 Q14 15 14 18 Q13 15 11 15 Q13 14 14 12 Z"),
        TRASH("M2 4 H16 M6 4 V2 H12 V4 M4 4 L5 16 H13 L14 4 M7 7 V13 M11 7 V13");

        private final String path;

        Symbol(String path) {
            this.path = path;
        }
    }

    private final SVGPath shape = new SVGPath();
    private Symbol symbol;

    public RelayIcon() {
        setMinSize(18, 18);
        setPrefSize(18, 18);
        setMaxSize(18, 18);
        setMouseTransparent(true);
        shape.getStyleClass().add("relay-icon");
        getChildren().add(shape);
    }

    public Symbol getSymbol() {
        return symbol;
    }

    public void setSymbol(Symbol symbol) {
        this.symbol = symbol;
        shape.setContent(symbol.path);
    }
}
