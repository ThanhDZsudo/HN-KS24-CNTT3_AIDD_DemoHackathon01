package com.pawcare.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.pawcare.exception.ApiException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class DateParserTest {

  @Test
  void parsesValidIsoDate() {
    assertEquals(LocalDate.of(2026, 12, 20), DateParser.parseStrictDate("2026-12-20", "checkInDate"));
    assertEquals(LocalDate.of(2024, 2, 29), DateParser.parseStrictDate("2024-02-29", "checkInDate"));
  }

  @Test
  void rejectsInvalidCalendarDateFeb31() {
    ApiException ex = assertThrows(
        ApiException.class,
        () -> DateParser.parseStrictDate("2026-02-31", "checkInDate"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());

    ApiException month13 = assertThrows(
        ApiException.class,
        () -> DateParser.parseStrictDate("2026-13-01", "checkInDate"));
    assertEquals(HttpStatus.BAD_REQUEST, month13.getStatus());
  }

  @Test
  void rejectsNonLeapFeb29() {
    ApiException ex = assertThrows(
        ApiException.class,
        () -> DateParser.parseStrictDate("2026-02-29", "newDate"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void rejectsWrongFormat() {
    ApiException ex = assertThrows(
        ApiException.class,
        () -> DateParser.parseStrictDate("20-12-2026", "date"));
    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
  }

  @Test
  void rejectsNullOrBlank() {
    ApiException nullEx = assertThrows(
        ApiException.class,
        () -> DateParser.parseStrictDate(null, "date"));
    assertEquals(HttpStatus.BAD_REQUEST, nullEx.getStatus());

    ApiException blankEx = assertThrows(
        ApiException.class,
        () -> DateParser.parseStrictDate("   ", "date"));
    assertEquals(HttpStatus.BAD_REQUEST, blankEx.getStatus());
  }
}
