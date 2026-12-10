package com.chatsystem.shared.ui;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DisplayDatesTest {
    @Test void datesUseDayMonthYearAndRejectInvalidDates() {
        var converter = DisplayDates.converter();
        assertEquals("04/12/2026", converter.toString(LocalDate.of(2026, 12, 4)));
        assertEquals(LocalDate.of(2026, 12, 4), converter.fromString("04/12/2026"));
        assertEquals("", converter.toString(null));
        assertNull(converter.fromString(" "));
        assertThrows(DateTimeParseException.class, () -> converter.fromString("31/02/2026"));
        assertThrows(DateTimeParseException.class, () -> converter.fromString("2026-12-04"));
    }

    @Test void chatTimestampsShowTheLocalOffsetAndPreservePrecisionInTheTooltip() {
        var instant = Instant.parse("2026-12-04T23:59:12.123Z");
        var zone = ZoneId.of("Asia/Ho_Chi_Minh");
        assertEquals("05/12/2026 06:59 +07:00", DisplayDates.shortTimestamp(instant, zone));
        assertEquals("05/12/2026 06:59:12.123 +07:00 [Asia/Ho_Chi_Minh]", DisplayDates.timestamp(instant, zone));
    }
}
