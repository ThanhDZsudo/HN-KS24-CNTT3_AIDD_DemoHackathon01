package com.pawcare.dto;

/** Request payload to create a new boarding stay. */
public record CreateStayRequest(
    String petName,
    String ownerName,
    String kennelType,
    String checkInDate,
    Integer nights) {}
