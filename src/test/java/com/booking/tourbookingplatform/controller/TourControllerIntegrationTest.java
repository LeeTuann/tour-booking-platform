package com.booking.tourbookingplatform.controller;

import com.booking.tourbookingplatform.entity.Tour;
import com.booking.tourbookingplatform.entity.TourItinerary;
import com.booking.tourbookingplatform.entity.TourSchedule;
import com.booking.tourbookingplatform.repository.TourItineraryRepository;
import com.booking.tourbookingplatform.repository.TourRepository;
import com.booking.tourbookingplatform.repository.TourScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TourControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TourRepository tourRepository;

    @Autowired
    private TourScheduleRepository tourScheduleRepository;

    @Autowired
    private TourItineraryRepository tourItineraryRepository;

    private Tour savedTour;

    @BeforeEach
    void setUp() {
        Tour tour = Tour.builder()
                .title("Tour Hạ Long 2N1Đ Integration Test")
                .slug("tour-ha-long-2n1d-it-" + System.nanoTime())
                .description("Du thuyền vịnh Hạ Long")
                .tourType("DOMESTIC")
                .departureLocation("Hà Nội")
                .durationDays(2)
                .durationNights(1)
                .basePrice(new BigDecimal("3200000.00"))
                .status("PUBLISHED")
                .inclusions("Ăn sáng, tàu tham quan")
                .exclusions("Đồ uống")
                .build();
        savedTour = tourRepository.save(tour);

        tourScheduleRepository.save(TourSchedule.builder()
                .tour(savedTour)
                .departureDate(LocalDate.of(2027, 5, 10))
                .returnDate(LocalDate.of(2027, 5, 11))
                .adultPrice(new BigDecimal("3200000.00"))
                .childPrice(new BigDecimal("2400000.00"))
                .infantPrice(new BigDecimal("500000.00"))
                .maxCapacity(30)
                .bookedSeats(10)
                .heldSeats(2)
                .status("OPEN")
                .build());

        tourItineraryRepository.save(TourItinerary.builder()
                .tour(savedTour)
                .dayNumber(1)
                .title("Ngày 1: Hà Nội - Hạ Long")
                .description("Lên du thuyền và tham quan hang Sửng Sốt")
                .build());
    }

    @Test
    void getTours_withoutFilters_worksWithNullParams() throws Exception {
        mockMvc.perform(get("/api/v1/tours"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Lấy danh sách tour thành công"))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    void getTours_withKeywordAndPriceRange_returnsMatchingTour() throws Exception {
        mockMvc.perform(get("/api/v1/tours")
                        .param("keyword", "Hạ Long")
                        .param("tourType", "DOMESTIC")
                        .param("departureLocation", "Hà Nội")
                        .param("minPrice", "3000000")
                        .param("maxPrice", "4000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(savedTour.getId()))
                .andExpect(jsonPath("$.data.content[0].slug").value(savedTour.getSlug()));
    }

    @Test
    void getTourById_returnsDetailWithSchedulesAndItineraries() throws Exception {
        mockMvc.perform(get("/api/v1/tours/{id}", savedTour.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(savedTour.getId()))
                .andExpect(jsonPath("$.data.schedules[0].availableSeats").value(18))
                .andExpect(jsonPath("$.data.itineraries[0].dayNumber").value(1));
    }

    @Test
    void getTourBySlug_returnsDetail() throws Exception {
        mockMvc.perform(get("/api/v1/tours/slug/{slug}", savedTour.getSlug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(savedTour.getId()))
                .andExpect(jsonPath("$.data.schedules.length()").value(1))
                .andExpect(jsonPath("$.data.itineraries.length()").value(1));
    }

    @Test
    void getTourSchedulesAndItineraries_returnLists() throws Exception {
        mockMvc.perform(get("/api/v1/tours/{id}/schedules", savedTour.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].availableSeats").value(18));

        mockMvc.perform(get("/api/v1/tours/{id}/itineraries", savedTour.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].title").value("Ngày 1: Hà Nội - Hạ Long"));
    }

    @Test
    void getTourById_whenNotFound_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/tours/{id}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Không tìm thấy tour"));
    }
}
