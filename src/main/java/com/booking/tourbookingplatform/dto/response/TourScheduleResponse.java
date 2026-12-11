package com.booking.tourbookingplatform.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
public record TourScheduleResponse(
        Long id,
        LocalDate departureDate,
        LocalDate returnDate,
        BigDecimal adultPrice,
        BigDecimal childPrice,
        BigDecimal infantPrice,
        Integer maxCapacity,
        Integer bookedSeats,
        Integer heldSeats,
        Integer availableSeats,
        String status
) {
}
