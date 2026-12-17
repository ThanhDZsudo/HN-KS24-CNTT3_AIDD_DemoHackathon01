package com.pawcare.service;

import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Provides the configured system reference date ({@code PAWCARE_TODAY}). */
@Component
public class TodayProvider {

  private final LocalDate today;

  public TodayProvider(@Value("${pawcare.today:2026-12-20}") String configuredToday) {
    this.today = DateParser.parseStrictDate(configuredToday, "pawcare.today");
  }

  public LocalDate getToday() {
    return today;
  }
}
