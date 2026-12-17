package com.pawcare.dto;

/** Daily capacity and completed-stay revenue report. */
public record DailyReportResponse(
    String date,
    KennelCapacityDto small,
    KennelCapacityDto large,
    int completedCount,
    int originalRevenue,
    int totalRescheduleFee,
    int totalDiscount,
    int actualRevenue) {}
