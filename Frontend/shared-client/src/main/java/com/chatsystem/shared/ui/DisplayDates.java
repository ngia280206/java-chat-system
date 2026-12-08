package com.chatsystem.shared.ui;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;
import javafx.scene.control.DatePicker;
import javafx.util.StringConverter;

public final class DisplayDates {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss", Locale.ROOT);

    private DisplayDates() {}

    public static String date(LocalDate value) { return DATE.format(value); }
    public static String utc(Instant value) { return TIME.withZone(ZoneOffset.UTC).format(value) + " UTC"; }
    public static String local(Instant value) { return TIME.withZone(ZoneId.systemDefault()).format(value); }
    public static String utcDate(Instant value) { return DATE.withZone(ZoneOffset.UTC).format(value); }

    public static DatePicker configure(DatePicker picker) {
        picker.setPromptText("DD/MM/YYYY");
        picker.setConverter(new StringConverter<>() {
            @Override public String toString(LocalDate value) { return value == null ? "" : date(value); }
            @Override public LocalDate fromString(String text) {
                return text == null || text.isBlank() ? null : LocalDate.parse(text.strip(), DATE);
            }
        });
        return picker;
    }
}
