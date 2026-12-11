package com.booking.tourbookingplatform.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record TourResponse(
        Long id,
        String title,
        String slug,
        String description,
        String tourType,
        String departureLocation,
        Integer durationDays,
        Integer durationNights,
        BigDecimal basePrice,
        String status,
        String inclusions,
        String exclusions
) {
}
