package com.booking.tourbookingplatform.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.List;

@Builder
public record TourDetailResponse(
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
        String exclusions,
        List<TourScheduleResponse> schedules,
        List<TourItineraryResponse> itineraries
) {
}
