package com.pawcare.dto;

import java.util.List;

/** Response payload after rescheduling a stay. */
public record RescheduleResponse(StayResponse stay, int fee, List<RescheduleLogDto> history) {}
