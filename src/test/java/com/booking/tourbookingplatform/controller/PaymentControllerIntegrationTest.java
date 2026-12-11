package com.booking.tourbookingplatform.controller;

import com.booking.tourbookingplatform.config.VnPayProperties;
import com.booking.tourbookingplatform.entity.Booking;
import com.booking.tourbookingplatform.entity.Payment;
import com.booking.tourbookingplatform.entity.Tour;
import com.booking.tourbookingplatform.entity.TourSchedule;
import com.booking.tourbookingplatform.entity.User;
import com.booking.tourbookingplatform.repository.BookingRepository;
import com.booking.tourbookingplatform.repository.PaymentRepository;
import com.booking.tourbookingplatform.repository.TourRepository;
import com.booking.tourbookingplatform.repository.TourScheduleRepository;
import com.booking.tourbookingplatform.repository.UserRepository;
import com.booking.tourbookingplatform.security.CustomUserDetails;
import com.booking.tourbookingplatform.util.VnPayUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PaymentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private VnPayProperties vnPayProperties;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private TourScheduleRepository tourScheduleRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    private User savedUser;
    private TourSchedule savedSchedule;
    private Booking savedBooking;

    @BeforeEach
    void setUp() {
        long suffix = System.nanoTime();
        savedUser = userRepository.save(User.builder()
                .email("payer-" + suffix + "@test.com")
                .password("encoded-password")
                .fullName("Nguyen Van A")
                .phone("090" + (suffix % 10000000))
                .role("CUSTOMER")
                .status("ACTIVE")
                .build());

        Tour savedTour = tourRepository.save(Tour.builder()
                .title("Tour Sapa 3N2Đ Payment Test")
                .slug("tour-sapa-payment-it-" + suffix)
                .description("Khám phá Sapa")
                .tourType("DOMESTIC")
                .departureLocation("Hà Nội")
                .durationDays(3)
                .durationNights(2)
                .basePrice(new BigDecimal("2000000.00"))
                .status("PUBLISHED")
                .build());

        savedSchedule = tourScheduleRepository.save(TourSchedule.builder()
                .tour(savedTour)
                .departureDate(LocalDate.of(2027, 6, 1))
                .returnDate(LocalDate.of(2027, 6, 3))
                .adultPrice(new BigDecimal("2000000.00"))
                .childPrice(new BigDecimal("1500000.00"))
                .infantPrice(new BigDecimal("500000.00"))
                .maxCapacity(20)
                .bookedSeats(0)
                .heldSeats(2)
                .status("OPEN")
                .build());

        savedBooking = bookingRepository.save(Booking.builder()
                .bookingCode("BK" + (suffix % 100000000))
                .user(savedUser)
                .tourSchedule(savedSchedule)
                .contactName("Nguyen Van A")
                .contactEmail(savedUser.getEmail())
                .contactPhone(savedUser.getPhone())
                .totalAdults(2)
                .totalChildren(0)
                .totalInfants(0)
                .totalAmount(new BigDecimal("4000000.00"))
                .status("PENDING_PAYMENT")
                .paymentDeadline(Instant.now().plus(15, ChronoUnit.MINUTES))
                .build());
    }

    @Test
    void createPaymentUrlAndHandleIpn_confirmsBookingAndMovesHeldSeatsToBookedSeats() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/v1/payments/vnpay/{bookingCode}", savedBooking.getBookingCode())
                        .with(SecurityMockMvcRequestPostProcessors.user(new CustomUserDetails(savedUser))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bookingCode").value(savedBooking.getBookingCode()))
                .andExpect(jsonPath("$.data.paymentUrl").value(org.hamcrest.Matchers.containsString("vnp_SecureHash=")))
                .andReturn();

        JsonNode root = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String txnRef = root.path("data").path("transactionId").asText();

        Payment savedPayment = paymentRepository.findByTransactionId(txnRef).orElseThrow();
        assertThat(savedPayment.getStatus()).isEqualTo("PENDING");

        Map<String, String> ipnParams = buildSignedCallbackParams(txnRef, "400000000", "00");

        mockMvc.perform(get("/api/v1/payments/vnpay-ipn")
                        .param("vnp_TmnCode", ipnParams.get("vnp_TmnCode"))
                        .param("vnp_Amount", ipnParams.get("vnp_Amount"))
                        .param("vnp_TxnRef", ipnParams.get("vnp_TxnRef"))
                        .param("vnp_ResponseCode", ipnParams.get("vnp_ResponseCode"))
                        .param("vnp_TransactionStatus", ipnParams.get("vnp_TransactionStatus"))
                        .param("vnp_PayDate", ipnParams.get("vnp_PayDate"))
                        .param("vnp_SecureHash", ipnParams.get("vnp_SecureHash")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("00"))
                .andExpect(jsonPath("$.Message").value("Confirm Success"));

        entityManager.flush();
        entityManager.clear();

        Booking updatedBooking = bookingRepository.findById(savedBooking.getId()).orElseThrow();
        Payment updatedPayment = paymentRepository.findByTransactionId(txnRef).orElseThrow();
        TourSchedule updatedSchedule = tourScheduleRepository.findById(savedSchedule.getId()).orElseThrow();

        assertThat(updatedBooking.getStatus()).isEqualTo("CONFIRMED");
        assertThat(updatedPayment.getStatus()).isEqualTo("SUCCESS");
        assertThat(updatedSchedule.getHeldSeats()).isZero();
        assertThat(updatedSchedule.getBookedSeats()).isEqualTo(2);

        // Idempotency check: duplicate IPN returns RspCode 02 without modifying seats again
        mockMvc.perform(get("/api/v1/payments/vnpay-ipn")
                        .param("vnp_TmnCode", ipnParams.get("vnp_TmnCode"))
                        .param("vnp_Amount", ipnParams.get("vnp_Amount"))
                        .param("vnp_TxnRef", ipnParams.get("vnp_TxnRef"))
                        .param("vnp_ResponseCode", ipnParams.get("vnp_ResponseCode"))
                        .param("vnp_TransactionStatus", ipnParams.get("vnp_TransactionStatus"))
                        .param("vnp_PayDate", ipnParams.get("vnp_PayDate"))
                        .param("vnp_SecureHash", ipnParams.get("vnp_SecureHash")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.RspCode").value("02"))
                .andExpect(jsonPath("$.Message").value("Order already confirmed"));

        entityManager.clear();
        TourSchedule scheduleAfterDuplicateIpn = tourScheduleRepository.findById(savedSchedule.getId()).orElseThrow();
        assertThat(scheduleAfterDuplicateIpn.getBookedSeats()).isEqualTo(2);
    }

    @Test
    void handleVnPayReturn_succeedsWithValidSignatureAndRejectsInvalidSignature() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/v1/payments/vnpay/{bookingCode}", savedBooking.getBookingCode())
                        .with(SecurityMockMvcRequestPostProcessors.user(new CustomUserDetails(savedUser))))
                .andExpect(status().isOk())
                .andReturn();

        String txnRef = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("transactionId").asText();

        Map<String, String> returnParams = buildSignedCallbackParams(txnRef, "400000000", "00");

        mockMvc.perform(get("/api/v1/payments/vnpay-return")
                        .param("vnp_TmnCode", returnParams.get("vnp_TmnCode"))
                        .param("vnp_Amount", returnParams.get("vnp_Amount"))
                        .param("vnp_TxnRef", returnParams.get("vnp_TxnRef"))
                        .param("vnp_ResponseCode", returnParams.get("vnp_ResponseCode"))
                        .param("vnp_TransactionStatus", returnParams.get("vnp_TransactionStatus"))
                        .param("vnp_PayDate", returnParams.get("vnp_PayDate"))
                        .param("vnp_SecureHash", returnParams.get("vnp_SecureHash")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.bookingCode").value(savedBooking.getBookingCode()));

        mockMvc.perform(get("/api/v1/payments/vnpay-return")
                        .param("vnp_TxnRef", txnRef)
                        .param("vnp_Amount", "400000000")
                        .param("vnp_ResponseCode", "00")
                        .param("vnp_SecureHash", "tampered_hash"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Chữ ký thanh toán không hợp lệ"));
    }

    private Map<String, String> buildSignedCallbackParams(String txnRef, String amount, String responseCode) {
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
