package com.booking.tourbookingplatform.service;

import com.booking.tourbookingplatform.dto.response.PaymentResponse;
import com.booking.tourbookingplatform.dto.response.PaymentUrlResponse;
import com.booking.tourbookingplatform.dto.response.VnPayIpnResponse;

import java.util.Map;

public interface PaymentService {
    PaymentUrlResponse createVnPayPaymentUrl(Long userId, String bookingCode, String clientIp);

    VnPayIpnResponse handleVnPayIpn(Map<String, String> params);

    PaymentResponse handleVnPayReturn(Map<String, String> params);
}
