package com.booking.tourbookingplatform.dto.response;

import lombok.Builder;

@Builder
public record TourItineraryResponse(
        Long id,
        Integer dayNumber,
        String title,
        String description
) {
}
