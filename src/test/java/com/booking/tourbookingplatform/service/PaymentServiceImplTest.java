package com.booking.tourbookingplatform.service;

import com.booking.tourbookingplatform.config.VnPayProperties;
import com.booking.tourbookingplatform.dto.response.PaymentResponse;
import com.booking.tourbookingplatform.dto.response.PaymentUrlResponse;
import com.booking.tourbookingplatform.dto.response.VnPayIpnResponse;
import com.booking.tourbookingplatform.entity.Booking;
import com.booking.tourbookingplatform.entity.Payment;
import com.booking.tourbookingplatform.entity.TourSchedule;
import com.booking.tourbookingplatform.entity.User;
import com.booking.tourbookingplatform.exception.AppException;
import com.booking.tourbookingplatform.exception.ErrorCode;
import com.booking.tourbookingplatform.repository.BookingRepository;
import com.booking.tourbookingplatform.repository.PaymentRepository;
import com.booking.tourbookingplatform.repository.TourScheduleRepository;
import com.booking.tourbookingplatform.service.impl.PaymentServiceImpl;
import com.booking.tourbookingplatform.util.VnPayUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private TourScheduleRepository tourScheduleRepository;

    private VnPayProperties vnPayProperties;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private User owner;
    private TourSchedule schedule;
    private Booking booking;
    private Payment pendingPayment;

    @BeforeEach
    void setUp() {
        vnPayProperties = new VnPayProperties();
        vnPayProperties.setTmnCode("DEMO_TMN_CODE");
        vnPayProperties.setHashSecret("DEMO_HASH_SECRET_KEY");
        vnPayProperties.setPayUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
        vnPayProperties.setReturnUrl("http://localhost:8080/api/v1/payments/vnpay-return");
        vnPayProperties.setVersion("2.1.0");
        vnPayProperties.setCommand("pay");
        vnPayProperties.setOrderType("other");

        paymentService = new PaymentServiceImpl(
                vnPayProperties,
                bookingRepository,
                paymentRepository,
                tourScheduleRepository
        );

        owner = User.builder().id(1L).email("user@test.com").status("ACTIVE").build();
        schedule = TourSchedule.builder()
                .id(10L)
                .maxCapacity(20)
                .bookedSeats(0)
                .heldSeats(2)
                .build();
        booking = Booking.builder()
                .id(100L)
                .bookingCode("BK12345678")
                .user(owner)
                .tourSchedule(schedule)
                .totalAdults(2)
                .totalChildren(0)
                .totalAmount(new BigDecimal("4000000.00"))
                .status("PENDING_PAYMENT")
                .paymentDeadline(Instant.now().plus(15, ChronoUnit.MINUTES))
                .build();
        pendingPayment = Payment.builder()
                .id(200L)
                .booking(booking)
                .transactionId("BK12345678_1700000000")
                .paymentMethod("VNPAY")
                .amount(new BigDecimal("4000000.00"))
                .status("PENDING")
                .build();
    }

    @Test
    void createVnPayPaymentUrl_savesPendingPaymentAndReturnsSignedUrl() {
        when(bookingRepository.findByBookingCode("BK12345678")).thenReturn(Optional.of(booking));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentUrlResponse response = paymentService.createVnPayPaymentUrl(1L, "BK12345678", "127.0.0.1");

        assertThat(response.bookingCode()).isEqualTo("BK12345678");
        assertThat(response.amount()).isEqualByComparingTo("4000000.00");
        assertThat(response.transactionId()).startsWith("BK12345678_");
        assertThat(response.paymentUrl())
                .startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?")
                .contains("vnp_Amount=400000000")
                .contains("vnp_SecureHash=");

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue().getStatus()).isEqualTo("PENDING");
        assertThat(paymentCaptor.getValue().getPaymentMethod()).isEqualTo("VNPAY");
    }

    @Test
    void createVnPayPaymentUrl_throwsOnAccessDeniedInvalidStatusAndExpired() {
        when(bookingRepository.findByBookingCode("BK12345678")).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> paymentService.createVnPayPaymentUrl(999L, "BK12345678", "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.BOOKING_ACCESS_DENIED);

        booking.setStatus("CONFIRMED");
        assertThatThrownBy(() -> paymentService.createVnPayPaymentUrl(1L, "BK12345678", "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.BOOKING_INVALID_STATUS);

        booking.setStatus("PENDING_PAYMENT");
        booking.setPaymentDeadline(Instant.now().minus(1, ChronoUnit.MINUTES));
        assertThatThrownBy(() -> paymentService.createVnPayPaymentUrl(1L, "BK12345678", "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.BOOKING_EXPIRED);
    }

    @Test
    void handleVnPayIpn_returns97WhenInvalidSignature() {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TxnRef", "BK12345678_1700000000");
        params.put("vnp_SecureHash", "bad_hash");

        VnPayIpnResponse response = paymentService.handleVnPayIpn(params);

        assertThat(response.rspCode()).isEqualTo("97");
    }

    @Test
    void handleVnPayIpn_returns01WhenOrderNotFound() {
        Map<String, String> params = signedParams("UNKNOWN_TXN", "400000000", "00");
        when(paymentRepository.findByTransactionId("UNKNOWN_TXN")).thenReturn(Optional.empty());

        VnPayIpnResponse response = paymentService.handleVnPayIpn(params);

        assertThat(response.rspCode()).isEqualTo("01");
    }

    @Test
    void handleVnPayIpn_returns04WhenAmountMismatch() {
        Map<String, String> params = signedParams("BK12345678_1700000000", "100000", "00");
        when(paymentRepository.findByTransactionId("BK12345678_1700000000"))
                .thenReturn(Optional.of(pendingPayment));

        VnPayIpnResponse response = paymentService.handleVnPayIpn(params);

        assertThat(response.rspCode()).isEqualTo("04");
    }

    @Test
    void handleVnPayIpn_returns02WhenAlreadyConfirmed() {
        pendingPayment.setStatus("SUCCESS");
        booking.setStatus("CONFIRMED");
        Map<String, String> params = signedParams("BK12345678_1700000000", "400000000", "00");
        when(paymentRepository.findByTransactionId("BK12345678_1700000000"))
                .thenReturn(Optional.of(pendingPayment));

        VnPayIpnResponse response = paymentService.handleVnPayIpn(params);

        assertThat(response.rspCode()).isEqualTo("02");
        verify(tourScheduleRepository, never()).confirmSeatsAtomic(any(), any(Integer.class));
    }

    @Test
    void handleVnPayIpn_confirmsBookingAndSeatsOnSuccess00() {
        Map<String, String> params = signedParams("BK12345678_1700000000", "400000000", "00");
        when(paymentRepository.findByTransactionId("BK12345678_1700000000"))
                .thenReturn(Optional.of(pendingPayment));
        when(tourScheduleRepository.confirmSeatsAtomic(10L, 2)).thenReturn(1);

        VnPayIpnResponse response = paymentService.handleVnPayIpn(params);

        assertThat(response.rspCode()).isEqualTo("00");
        assertThat(booking.getStatus()).isEqualTo("CONFIRMED");
        assertThat(pendingPayment.getStatus()).isEqualTo("SUCCESS");
        assertThat(pendingPayment.getPaymentTime()).isNotNull();
        verify(tourScheduleRepository).confirmSeatsAtomic(10L, 2);
        verify(bookingRepository).save(booking);
        verify(paymentRepository).save(pendingPayment);
    }

    @Test
    void handleVnPayIpn_marksPaymentFailedAndKeepsBookingPendingWhenResponseCodeNot00() {
        Map<String, String> params = signedParams("BK12345678_1700000000", "400000000", "24");
        when(paymentRepository.findByTransactionId("BK12345678_1700000000"))
                .thenReturn(Optional.of(pendingPayment));

        VnPayIpnResponse response = paymentService.handleVnPayIpn(params);

        assertThat(response.rspCode()).isEqualTo("00");
        assertThat(pendingPayment.getStatus()).isEqualTo("FAILED");
        assertThat(booking.getStatus()).isEqualTo("PENDING_PAYMENT");
        verify(tourScheduleRepository, never()).confirmSeatsAtomic(any(), any(Integer.class));
    }

    @Test
    void handleVnPayReturn_throwsOnInvalidSignatureAndProcessesValidReturn() {
        assertThatThrownBy(() -> paymentService.handleVnPayReturn(Map.of("vnp_SecureHash", "invalid")))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_PAYMENT_SIGNATURE);

        Map<String, String> params = signedParams("BK12345678_1700000000", "400000000", "00");
        when(paymentRepository.findByTransactionId("BK12345678_1700000000"))
                .thenReturn(Optional.of(pendingPayment));
        when(tourScheduleRepository.confirmSeatsAtomic(10L, 2)).thenReturn(1);

        PaymentResponse response = paymentService.handleVnPayReturn(params);

        assertThat(response.status()).isEqualTo("SUCCESS");
        assertThat(response.bookingCode()).isEqualTo("BK12345678");
        assertThat(booking.getStatus()).isEqualTo("CONFIRMED");
    }

    private Map<String, String> signedParams(String txnRef, String amount, String responseCode) {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TmnCode", vnPayProperties.getTmnCode());
        params.put("vnp_Amount", amount);
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_ResponseCode", responseCode);
        params.put("vnp_TransactionStatus", responseCode);
        params.put("vnp_PayDate", "20261211101500");
        params.put("vnp_SecureHash", VnPayUtil.hmacSHA512(
                vnPayProperties.getHashSecret(),
                VnPayUtil.buildHashData(params)
        ));
        return params;
    }
}
