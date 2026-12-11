package com.booking.tourbookingplatform.service.impl;

import com.booking.tourbookingplatform.config.VnPayProperties;
import com.booking.tourbookingplatform.dto.response.PaymentResponse;
import com.booking.tourbookingplatform.dto.response.PaymentUrlResponse;
import com.booking.tourbookingplatform.dto.response.VnPayIpnResponse;
import com.booking.tourbookingplatform.entity.Booking;
import com.booking.tourbookingplatform.entity.Payment;
import com.booking.tourbookingplatform.exception.AppException;
import com.booking.tourbookingplatform.exception.ErrorCode;
import com.booking.tourbookingplatform.repository.BookingRepository;
import com.booking.tourbookingplatform.repository.PaymentRepository;
import com.booking.tourbookingplatform.repository.TourScheduleRepository;
import com.booking.tourbookingplatform.service.PaymentService;
import com.booking.tourbookingplatform.util.VnPayUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter VNPAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final BigDecimal VNPAY_AMOUNT_MULTIPLIER = BigDecimal.valueOf(100);

    private final VnPayProperties vnPayProperties;
    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final TourScheduleRepository tourScheduleRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentUrlResponse createVnPayPaymentUrl(Long userId, String bookingCode, String clientIp) {
        Booking booking = bookingRepository.findByBookingCode(bookingCode)
                .orElseThrow(() -> new AppException(ErrorCode.BOOKING_NOT_FOUND));

        if (!booking.getUser().getId().equals(userId)) {
            throw new AppException(ErrorCode.BOOKING_ACCESS_DENIED);
        }
        if (!"PENDING_PAYMENT".equals(booking.getStatus())) {
            throw new AppException(ErrorCode.BOOKING_INVALID_STATUS);
        }
        Instant now = Instant.now();
        if (booking.getPaymentDeadline() != null && booking.getPaymentDeadline().isBefore(now)) {
            throw new AppException(ErrorCode.BOOKING_EXPIRED);
        }

        String txnRef = booking.getBookingCode() + "_" + System.currentTimeMillis();
        Payment payment = Payment.builder()
                .booking(booking)
                .transactionId(txnRef)
                .paymentMethod("VNPAY")
                .amount(booking.getTotalAmount())
                .status("PENDING")
                .build();
        paymentRepository.save(payment);

        Instant expireTime = booking.getPaymentDeadline() != null
                ? booking.getPaymentDeadline()
                : now.plus(15, ChronoUnit.MINUTES);

        String vnpAmount = booking.getTotalAmount()
                .multiply(VNPAY_AMOUNT_MULTIPLIER)
                .setScale(0, RoundingMode.HALF_UP)
                .toPlainString();

        Map<String, String> vnpParams = new HashMap<>();
        vnpParams.put("vnp_Version", vnPayProperties.getVersion());
        vnpParams.put("vnp_Command", vnPayProperties.getCommand());
        vnpParams.put("vnp_TmnCode", vnPayProperties.getTmnCode());
        vnpParams.put("vnp_Amount", vnpAmount);
        vnpParams.put("vnp_CurrCode", "VND");
        vnpParams.put("vnp_TxnRef", txnRef);
        vnpParams.put("vnp_OrderInfo", "Thanh toan don dat tour " + booking.getBookingCode());
        vnpParams.put("vnp_OrderType", vnPayProperties.getOrderType());
        vnpParams.put("vnp_Locale", "vn");
        vnpParams.put("vnp_ReturnUrl", vnPayProperties.getReturnUrl());
        vnpParams.put("vnp_IpAddr", clientIp != null && !clientIp.isBlank() ? clientIp : "127.0.0.1");
        vnpParams.put("vnp_CreateDate", VNPAY_DATE_FORMATTER.format(now.atZone(VN_ZONE)));
        vnpParams.put("vnp_ExpireDate", VNPAY_DATE_FORMATTER.format(expireTime.atZone(VN_ZONE)));

        String signedQuery = VnPayUtil.buildSignedQuery(vnpParams, vnPayProperties.getHashSecret());
        String paymentUrl = vnPayProperties.getPayUrl() + "?" + signedQuery;

        return PaymentUrlResponse.builder()
                .bookingCode(booking.getBookingCode())
                .transactionId(txnRef)
                .amount(booking.getTotalAmount())
                .paymentUrl(paymentUrl)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VnPayIpnResponse handleVnPayIpn(Map<String, String> params) {
        if (!VnPayUtil.verifySignature(params, vnPayProperties.getHashSecret())) {
            return new VnPayIpnResponse("97", "Invalid Checksum");
        }

        String txnRef = params.get("vnp_TxnRef");
        Payment payment = txnRef != null ? paymentRepository.findByTransactionId(txnRef).orElse(null) : null;
        if (payment == null) {
            return new VnPayIpnResponse("01", "Order not found");
        }

        if (!isValidAmount(payment, params.get("vnp_Amount"))) {
            return new VnPayIpnResponse("04", "Invalid amount");
        }

        if (!"PENDING".equals(payment.getStatus()) || "CONFIRMED".equals(payment.getBooking().getStatus())) {
            return new VnPayIpnResponse("02", "Order already confirmed");
        }

        return processPaymentOutcome(payment, params);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponse handleVnPayReturn(Map<String, String> params) {
        if (!VnPayUtil.verifySignature(params, vnPayProperties.getHashSecret())) {
            throw new AppException(ErrorCode.INVALID_PAYMENT_SIGNATURE);
        }

        String txnRef = params.get("vnp_TxnRef");
        Payment payment = paymentRepository.findByTransactionId(txnRef)
                .orElseThrow(() -> new AppException(ErrorCode.PAYMENT_NOT_FOUND));

        String rawAmount = params.get("vnp_Amount");
        if (rawAmount != null && !rawAmount.isBlank() && !isValidAmount(payment, rawAmount)) {
            throw new AppException(ErrorCode.INVALID_PAYMENT_SIGNATURE);
        }

        if ("PENDING".equals(payment.getStatus())) {
            processPaymentOutcome(payment, params);
        }

        return PaymentResponse.builder()
                .transactionId(payment.getTransactionId())
                .bookingCode(payment.getBooking().getBookingCode())
                .paymentMethod(payment.getPaymentMethod())
                .amount(payment.getAmount())
                .status(payment.getStatus())
                .responseCode(params.get("vnp_ResponseCode"))
                .paymentTime(payment.getPaymentTime())
                .build();
    }

    private VnPayIpnResponse processPaymentOutcome(Payment payment, Map<String, String> params) {
        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.get("vnp_TransactionStatus");
        boolean isSuccess = "00".equals(responseCode)
                && (transactionStatus == null || "00".equals(transactionStatus));

        if (!isSuccess) {
            payment.setStatus("FAILED");
            payment.setPaymentTime(Instant.now());
            paymentRepository.save(payment);
            return new VnPayIpnResponse("00", "Confirm Success");
        }

        Booking booking = payment.getBooking();
        if (!"PENDING_PAYMENT".equals(booking.getStatus())) {
            payment.setStatus("FAILED");
            payment.setPaymentTime(Instant.now());
            paymentRepository.save(payment);
            return new VnPayIpnResponse("02", "Order already confirmed");
        }

        int totalAdults = booking.getTotalAdults() != null ? booking.getTotalAdults() : 0;
        int totalChildren = booking.getTotalChildren() != null ? booking.getTotalChildren() : 0;
        int totalSeats = totalAdults + totalChildren;

        int updatedRows = tourScheduleRepository.confirmSeatsAtomic(booking.getTourSchedule().getId(), totalSeats);
        if (updatedRows == 0) {
            payment.setStatus("FAILED");
            payment.setPaymentTime(Instant.now());
            paymentRepository.save(payment);
            return new VnPayIpnResponse("99", "Unable to confirm seats");
        }

        booking.setStatus("CONFIRMED");
        bookingRepository.save(booking);

        payment.setStatus("SUCCESS");
        payment.setPaymentTime(parsePayDateOrNow(params.get("vnp_PayDate")));
        paymentRepository.save(payment);

        return new VnPayIpnResponse("00", "Confirm Success");
    }

    private boolean isValidAmount(Payment payment, String rawVnpAmount) {
        if (rawVnpAmount == null || rawVnpAmount.isBlank() || payment.getAmount() == null) {
            return false;
        }
        try {
            long receivedAmount = Long.parseLong(rawVnpAmount.trim());
            long expectedAmount = payment.getAmount()
                    .multiply(VNPAY_AMOUNT_MULTIPLIER)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValue();
            return receivedAmount == expectedAmount;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private Instant parsePayDateOrNow(String payDate) {
        if (payDate == null || payDate.isBlank()) {
            return Instant.now();
        }
        try {
            return LocalDateTime.parse(payDate.trim(), VNPAY_DATE_FORMATTER)
                    .atZone(VN_ZONE)
                    .toInstant();
        } catch (DateTimeParseException ex) {
            return Instant.now();
        }
    }
}
