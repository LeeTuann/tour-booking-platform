package com.booking.tourbookingplatform.dto.response;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record PaymentUrlResponse(
        String bookingCode,
        String transactionId,
        BigDecimal amount,
        String paymentUrl
) {
}
