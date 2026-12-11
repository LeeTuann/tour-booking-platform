package com.booking.tourbookingplatform.service.impl;

import com.booking.tourbookingplatform.dto.response.TourDetailResponse;
import com.booking.tourbookingplatform.dto.response.TourItineraryResponse;
import com.booking.tourbookingplatform.dto.response.TourResponse;
import com.booking.tourbookingplatform.dto.response.TourScheduleResponse;
import com.booking.tourbookingplatform.entity.Tour;
import com.booking.tourbookingplatform.entity.TourItinerary;
import com.booking.tourbookingplatform.entity.TourSchedule;
import com.booking.tourbookingplatform.exception.AppException;
import com.booking.tourbookingplatform.exception.ErrorCode;
import com.booking.tourbookingplatform.repository.TourItineraryRepository;
import com.booking.tourbookingplatform.repository.TourRepository;
import com.booking.tourbookingplatform.repository.TourScheduleRepository;
import com.booking.tourbookingplatform.service.TourService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TourServiceImpl implements TourService {
    private final TourRepository tourRepository;
    private final TourScheduleRepository tourScheduleRepository;
    private final TourItineraryRepository tourItineraryRepository;

    @Override
    public Page<TourResponse> getTours(
            String keyword,
            String tourType,
            String departureLocation,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {
        return tourRepository.searchTours(
                normalizeFilter(keyword),
                normalizeFilter(tourType),
                normalizeFilter(departureLocation),
                minPrice,
                maxPrice,
                pageable
        ).map(this::toResponse);
    }

    @Override
    public TourDetailResponse getTourById(Long id) {
        Tour tour = tourRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.TOUR_NOT_FOUND));
        return toDetailResponse(tour);
    }

    @Override
    public TourDetailResponse getTourBySlug(String slug) {
        Tour tour = tourRepository.findBySlug(slug)
                .orElseThrow(() -> new AppException(ErrorCode.TOUR_NOT_FOUND));
        return toDetailResponse(tour);
    }

    @Override
    public List<TourScheduleResponse> getTourSchedules(Long tourId) {
        if (!tourRepository.existsById(tourId)) {
            throw new AppException(ErrorCode.TOUR_NOT_FOUND);
        }
        return tourScheduleRepository.findByTourIdOrderByDepartureDateAsc(tourId).stream()
                .map(this::toScheduleResponse)
                .toList();
    }

    @Override
    public List<TourItineraryResponse> getTourItineraries(Long tourId) {
        if (!tourRepository.existsById(tourId)) {
            throw new AppException(ErrorCode.TOUR_NOT_FOUND);
        }
        return tourItineraryRepository.findByTourIdOrderByDayNumberAsc(tourId).stream()
                .map(this::toItineraryResponse)
                .toList();
    }

    private String normalizeFilter(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    private TourResponse toResponse(Tour tour) {
        return TourResponse.builder()
                .id(tour.getId())
                .title(tour.getTitle())
                .slug(tour.getSlug())
                .description(tour.getDescription())
                .tourType(tour.getTourType())
                .departureLocation(tour.getDepartureLocation())
                .durationDays(tour.getDurationDays())
                .durationNights(tour.getDurationNights())
                .basePrice(tour.getBasePrice())
                .status(tour.getStatus())
                .inclusions(tour.getInclusions())
                .exclusions(tour.getExclusions())
                .build();
    }

    private TourDetailResponse toDetailResponse(Tour tour) {
        List<TourScheduleResponse> schedules = tourScheduleRepository
                .findByTourIdOrderByDepartureDateAsc(tour.getId())
                .stream()
                .map(this::toScheduleResponse)
                .toList();
        List<TourItineraryResponse> itineraries = tourItineraryRepository
                .findByTourIdOrderByDayNumberAsc(tour.getId())
                .stream()
                .map(this::toItineraryResponse)
                .toList();

        return TourDetailResponse.builder()
                .id(tour.getId())
                .title(tour.getTitle())
                .slug(tour.getSlug())
                .description(tour.getDescription())
                .tourType(tour.getTourType())
                .departureLocation(tour.getDepartureLocation())
                .durationDays(tour.getDurationDays())
                .durationNights(tour.getDurationNights())
                .basePrice(tour.getBasePrice())
                .status(tour.getStatus())
                .inclusions(tour.getInclusions())
                .exclusions(tour.getExclusions())
                .schedules(schedules)
                .itineraries(itineraries)
                .build();
    }

    private TourScheduleResponse toScheduleResponse(TourSchedule schedule) {
        int max = schedule.getMaxCapacity() != null ? schedule.getMaxCapacity() : 0;
        int booked = schedule.getBookedSeats() != null ? schedule.getBookedSeats() : 0;
        int held = schedule.getHeldSeats() != null ? schedule.getHeldSeats() : 0;
        int availableSeats = Math.max(0, max - (booked + held));

        return TourScheduleResponse.builder()
                .id(schedule.getId())
                .departureDate(schedule.getDepartureDate())
                .returnDate(schedule.getReturnDate())
                .adultPrice(schedule.getAdultPrice())
                .childPrice(schedule.getChildPrice())
                .infantPrice(schedule.getInfantPrice())
                .maxCapacity(schedule.getMaxCapacity())
                .bookedSeats(schedule.getBookedSeats())
                .heldSeats(schedule.getHeldSeats())
                .availableSeats(availableSeats)
                .status(schedule.getStatus())
                .build();
    }

    private TourItineraryResponse toItineraryResponse(TourItinerary itinerary) {
        return TourItineraryResponse.builder()
                .id(itinerary.getId())
                .dayNumber(itinerary.getDayNumber())
                .title(itinerary.getTitle())
                .description(itinerary.getDescription())
                .build();
    }
}
