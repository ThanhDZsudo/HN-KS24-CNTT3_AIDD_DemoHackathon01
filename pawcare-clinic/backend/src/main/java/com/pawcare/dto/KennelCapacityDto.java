package com.pawcare.dto;

/** Daily occupancy summary for one kennel type. */
public record KennelCapacityDto(int used, int available, int capacity) {}
