package com.pawcare.dto;

import com.pawcare.model.Stay;
import com.pawcare.model.StayStatus;

/** Public stay representation returned by API endpoints. */
public record StayResponse(
    Long id,
    String petName,
    String ownerName,
    String kennelType,
    String checkInDate,
    int nights,
    int totalPrice,
    int rescheduleCount,
    int totalFee,
    String loyaltyCode,
    int discount,
    Integer finalAmount,
    String status) {

  public static StayResponse from(Stay stay) {
    Integer resolvedFinal =
        stay.getStatus() == StayStatus.COMPLETED
            ? Integer.valueOf(stay.getEffectiveFinalAmount())
            : stay.getFinalAmount();
    return new StayResponse(
        stay.getId(),
        stay.getPetName(),
        stay.getOwnerName(),
        stay.getKennelType().name(),
        stay.getCheckInDate().toString(),
        stay.getNights(),
        stay.getTotalPrice(),
        stay.getRescheduleCount(),
        stay.getTotalFee(),
        stay.getLoyaltyCode(),
        stay.getDiscount(),
        resolvedFinal,
        stay.getStatus().name());
  }
}
