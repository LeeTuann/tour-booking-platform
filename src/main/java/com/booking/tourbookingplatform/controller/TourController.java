package com.booking.tourbookingplatform.controller;

import com.booking.tourbookingplatform.dto.response.ApiResponse;
import com.booking.tourbookingplatform.dto.response.TourDetailResponse;
import com.booking.tourbookingplatform.dto.response.TourItineraryResponse;
import com.booking.tourbookingplatform.dto.response.TourResponse;
import com.booking.tourbookingplatform.dto.response.TourScheduleResponse;
import com.booking.tourbookingplatform.service.TourService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tours")
@RequiredArgsConstructor
public class TourController {
    private final TourService tourService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<TourResponse>>> getTours(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tourType,
            @RequestParam(required = false) String departureLocation,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @PageableDefault(size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        Page<TourResponse> tours = tourService.getTours(
                keyword,
                tourType,
                departureLocation,
                minPrice,
                maxPrice,
                pageable
        );
        return ResponseEntity.ok(ApiResponse.success(tours, "Lấy danh sách tour thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TourDetailResponse>> getTourById(@PathVariable Long id) {
        TourDetailResponse tour = tourService.getTourById(id);
        return ResponseEntity.ok(ApiResponse.success(tour, "Lấy chi tiết tour thành công"));
    }

    @GetMapping("/slug/{slug}")
    public ResponseEntity<ApiResponse<TourDetailResponse>> getTourBySlug(@PathVariable String slug) {
        TourDetailResponse tour = tourService.getTourBySlug(slug);
        return ResponseEntity.ok(ApiResponse.success(tour, "Lấy chi tiết tour thành công"));
    }

    @GetMapping("/{id}/schedules")
    public ResponseEntity<ApiResponse<List<TourScheduleResponse>>> getTourSchedules(@PathVariable Long id) {
        List<TourScheduleResponse> schedules = tourService.getTourSchedules(id);
        return ResponseEntity.ok(ApiResponse.success(schedules, "Lấy danh sách lịch khởi hành thành công"));
    }

    @GetMapping("/{id}/itineraries")
    public ResponseEntity<ApiResponse<List<TourItineraryResponse>>> getTourItineraries(@PathVariable Long id) {
        List<TourItineraryResponse> itineraries = tourService.getTourItineraries(id);
        return ResponseEntity.ok(ApiResponse.success(itineraries, "Lấy lịch trình tour thành công"));
    }
}
