package com.chatsystem.shared.ui;

import java.time.*;
import java.time.format.*;
import java.time.temporal.ChronoField;
import java.util.Locale;
import javafx.scene.control.DatePicker;
import javafx.util.StringConverter;

/** Presentation-only dates. API instants and UTC filter boundaries remain unchanged. */
public final class DisplayDates {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter STAMP = new DateTimeFormatterBuilder().append(DATE)
            .appendPattern(" HH:mm:ss").appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
            .toFormatter(Locale.ROOT);
    private DisplayDates() { }
    public static String date(LocalDate value) { return value == null ? "" : DATE.format(value); }
    public static String utcDate(Instant value) { return value == null ? "" : date(value.atZone(ZoneOffset.UTC).toLocalDate()); }
    public static String utcTimestamp(Instant value) { return value == null ? "" : STAMP.withZone(ZoneOffset.UTC).format(value) + " UTC"; }
    public static String shortTimestamp(Instant value, ZoneId zone) {
        return value == null ? "" : DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm XXX", Locale.ROOT).withZone(zone).format(value);
    }
    public static String timestamp(Instant value, ZoneId zone) {
        if (value == null) return "";
        var local = value.atZone(zone);
        return STAMP.format(local) + " " + local.getOffset() + " [" + zone.getId() + "]";
    }
    public static StringConverter<LocalDate> converter() {
        return new StringConverter<>() {
            @Override public String toString(LocalDate value) { return date(value); }
            @Override public LocalDate fromString(String value) {
                return value == null || value.isBlank() ? null : LocalDate.parse(value.strip(), DATE);
            }
        };
    }
    public static void configure(DatePicker picker) { picker.setConverter(converter()); picker.setPromptText("DD/MM/YYYY"); }
}
