package com.pawcare.dto;

/** Request payload to complete a stay with an optional loyalty code. */
public record CompleteStayRequest(String loyaltyCode) {}
