package com.pawcare.dto;

/** Request payload to reschedule a stay check-in date. */
public record RescheduleRequest(String newDate) {}
