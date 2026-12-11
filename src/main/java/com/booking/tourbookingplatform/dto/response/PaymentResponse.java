package com.booking.tourbookingplatform.dto.response;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;

@Builder
public record PaymentResponse(
        String transactionId,
        String bookingCode,
        String paymentMethod,
        BigDecimal amount,
        String status,
        String responseCode,
        Instant paymentTime
) {
}
