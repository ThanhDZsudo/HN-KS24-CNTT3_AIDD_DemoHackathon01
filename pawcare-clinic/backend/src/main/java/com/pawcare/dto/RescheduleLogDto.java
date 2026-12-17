package com.pawcare.dto;

import com.pawcare.model.RescheduleLog;

/** Single check-in date reschedule history entry. */
public record RescheduleLogDto(
    Long id,
    Long stayId,
    String oldDate,
    String newDate,
    int daysBefore,
    int fee,
    String rescheduledAt) {

  public static RescheduleLogDto from(RescheduleLog log) {
    return new RescheduleLogDto(
        log.getId(),
        log.getStay().getId(),
        log.getOldDate().toString(),
        log.getNewDate().toString(),
        log.getDaysBefore(),
        log.getFee(),
        log.getRescheduledAt().toString());
  }
}
