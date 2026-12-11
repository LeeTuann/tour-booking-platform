package com.booking.tourbookingplatform.controller;

import com.booking.tourbookingplatform.dto.response.ApiResponse;
import com.booking.tourbookingplatform.dto.response.PaymentResponse;
import com.booking.tourbookingplatform.dto.response.PaymentUrlResponse;
import com.booking.tourbookingplatform.dto.response.VnPayIpnResponse;
import com.booking.tourbookingplatform.security.CustomUserDetails;
import com.booking.tourbookingplatform.service.PaymentService;
import com.booking.tourbookingplatform.util.VnPayUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/vnpay/{bookingCode}")
    public ResponseEntity<ApiResponse<PaymentUrlResponse>> createVnPayPaymentUrl(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @PathVariable String bookingCode,
            HttpServletRequest request
    ) {
        String clientIp = VnPayUtil.getClientIp(request);
        PaymentUrlResponse response = paymentService.createVnPayPaymentUrl(
                currentUser.getUser().getId(),
                bookingCode,
                clientIp
        );
        return ResponseEntity.ok(ApiResponse.success(response, "Tạo đường dẫn thanh toán VNPay thành công"));
    }

    @GetMapping("/vnpay-ipn")
    public ResponseEntity<VnPayIpnResponse> handleVnPayIpn(@RequestParam Map<String, String> params) {
        return ResponseEntity.ok(paymentService.handleVnPayIpn(params));
    }

    @GetMapping("/vnpay-return")
    public ResponseEntity<ApiResponse<PaymentResponse>> handleVnPayReturn(@RequestParam Map<String, String> params) {
        PaymentResponse response = paymentService.handleVnPayReturn(params);
        String message = "SUCCESS".equals(response.status())
                ? "Thanh toán thành công"
                : "Thanh toán thất bại";
        return ResponseEntity.ok(ApiResponse.success(response, message));
    }
}
