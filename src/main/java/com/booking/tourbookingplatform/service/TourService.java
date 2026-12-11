package com.booking.tourbookingplatform.service;

import com.booking.tourbookingplatform.dto.response.TourDetailResponse;
import com.booking.tourbookingplatform.dto.response.TourItineraryResponse;
import com.booking.tourbookingplatform.dto.response.TourResponse;
import com.booking.tourbookingplatform.dto.response.TourScheduleResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface TourService {
    Page<TourResponse> getTours(
            String keyword,
            String tourType,
            String departureLocation,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    TourDetailResponse getTourById(Long id);

    TourDetailResponse getTourBySlug(String slug);

    List<TourScheduleResponse> getTourSchedules(Long tourId);

    List<TourItineraryResponse> getTourItineraries(Long tourId);
}
