package com.chatsystem.shared.ui;
import java.time.*;
import java.time.format.DateTimeParseException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DisplayDatesTest {
 @Test void datesUseUnambiguousDayMonthYearAndStrictParsing() {
  assertEquals("04/12/2026", DisplayDates.date(LocalDate.of(2026,12,4)));
  assertEquals(LocalDate.of(2026,12,4), DisplayDates.converter().fromString("04/12/2026"));
  assertEquals("", DisplayDates.converter().toString(null));
  assertNull(DisplayDates.converter().fromString(" "));
  assertThrows(DateTimeParseException.class, () -> DisplayDates.converter().fromString("31/02/2026"));
  assertThrows(DateTimeParseException.class, () -> DisplayDates.converter().fromString("2026-12-04"));
 }
 @Test void timestampsRetainTimeAndExplicitZone() {
  var instant = Instant.parse("2026-12-04T23:59:12.123Z");
  assertEquals("05/12/2026 06:59 +07:00", DisplayDates.shortTimestamp(instant, ZoneId.of("Asia/Ho_Chi_Minh")));
  assertEquals("04/12/2026 23:59:12.123 UTC", DisplayDates.utcTimestamp(instant));
  assertEquals("05/12/2026 06:59:12.123 +07:00 [Asia/Ho_Chi_Minh]", DisplayDates.timestamp(instant, ZoneId.of("Asia/Ho_Chi_Minh")));
 }
}
