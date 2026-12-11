package com.booking.tourbookingplatform.service;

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
import com.booking.tourbookingplatform.service.impl.TourServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TourServiceImplTest {

    @Mock
    private TourRepository tourRepository;

    @Mock
    private TourScheduleRepository tourScheduleRepository;

    @Mock
    private TourItineraryRepository tourItineraryRepository;

    @InjectMocks
    private TourServiceImpl tourService;

    private Tour sampleTour;

    @BeforeEach
    void setUp() {
        sampleTour = Tour.builder()
                .id(1L)
                .title("Tour Đà Nẵng - Hội An 3N2Đ")
                .slug("tour-da-nang-hoi-an-3n2d")
                .description("Khám phá miền Trung")
                .tourType("DOMESTIC")
                .departureLocation("Hà Nội")
                .durationDays(3)
                .durationNights(2)
                .basePrice(new BigDecimal("4500000.00"))
                .status("PUBLISHED")
                .inclusions("Vé máy bay, khách sạn")
                .exclusions("Chi phí cá nhân")
                .build();
    }

    @Test
    void getTours_normalizesNullAndBlankFilters() {
        Pageable pageable = PageRequest.of(0, 10);
        when(tourRepository.searchTours("", "", "", null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(sampleTour), pageable, 1));

        Page<TourResponse> result = tourService.getTours(null, "   ", null, null, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).title()).isEqualTo("Tour Đà Nẵng - Hội An 3N2Đ");
        verify(tourRepository).searchTours("", "", "", null, null, pageable);
    }

    @Test
    void getTours_passesTrimmedLowercaseFiltersAndPriceRange() {
        Pageable pageable = PageRequest.of(0, 5);
        BigDecimal minPrice = new BigDecimal("2000000");
        BigDecimal maxPrice = new BigDecimal("5000000");
        when(tourRepository.searchTours("đà nẵng", "domestic", "hà nội", minPrice, maxPrice, pageable))
                .thenReturn(new PageImpl<>(List.of(sampleTour), pageable, 1));

        Page<TourResponse> result = tourService.getTours("  Đà Nẵng ", "DOMESTIC", " Hà Nội ", minPrice, maxPrice, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).slug()).isEqualTo("tour-da-nang-hoi-an-3n2d");
        verify(tourRepository).searchTours("đà nẵng", "domestic", "hà nội", minPrice, maxPrice, pageable);
    }

    @Test
    void getTourById_returnsDetailWithSchedulesAndItinerariesAndSafeAvailableSeats() {
        TourSchedule scheduleWithCounts = TourSchedule.builder()
                .id(10L)
                .tour(sampleTour)
                .departureDate(LocalDate.of(2027, 1, 15))
                .returnDate(LocalDate.of(2027, 1, 17))
                .adultPrice(new BigDecimal("4500000.00"))
                .childPrice(new BigDecimal("3500000.00"))
                .infantPrice(new BigDecimal("500000.00"))
                .maxCapacity(20)
                .bookedSeats(5)
                .heldSeats(3)
                .status("OPEN")
                .build();

        TourSchedule scheduleWithNullSeats = TourSchedule.builder()
                .id(11L)
                .tour(sampleTour)
                .departureDate(LocalDate.of(2027, 2, 10))
                .returnDate(LocalDate.of(2027, 2, 12))
                .adultPrice(new BigDecimal("4700000.00"))
                .maxCapacity(15)
                .bookedSeats(null)
                .heldSeats(null)
                .status("OPEN")
                .build();

        TourItinerary day1 = TourItinerary.builder()
                .id(100L)
                .tour(sampleTour)
                .dayNumber(1)
                .title("Ngày 1: Hà Nội - Đà Nẵng")
                .description("Tham quan bán đảo Sơn Trà")
                .build();

        when(tourRepository.findById(1L)).thenReturn(Optional.of(sampleTour));
        when(tourScheduleRepository.findByTourIdOrderByDepartureDateAsc(1L))
                .thenReturn(List.of(scheduleWithCounts, scheduleWithNullSeats));
        when(tourItineraryRepository.findByTourIdOrderByDayNumberAsc(1L))
                .thenReturn(List.of(day1));

        TourDetailResponse detail = tourService.getTourById(1L);

        assertThat(detail.id()).isEqualTo(1L);
        assertThat(detail.schedules()).hasSize(2);
        assertThat(detail.schedules().get(0).availableSeats()).isEqualTo(12);
        assertThat(detail.schedules().get(1).availableSeats()).isEqualTo(15);
        assertThat(detail.itineraries()).hasSize(1);
        assertThat(detail.itineraries().get(0).dayNumber()).isEqualTo(1);
    }

    @Test
    void getTourBySlug_returnsDetailResponse() {
        when(tourRepository.findBySlug("tour-da-nang-hoi-an-3n2d")).thenReturn(Optional.of(sampleTour));
        when(tourScheduleRepository.findByTourIdOrderByDepartureDateAsc(1L)).thenReturn(List.of());
        when(tourItineraryRepository.findByTourIdOrderByDayNumberAsc(1L)).thenReturn(List.of());

        TourDetailResponse detail = tourService.getTourBySlug("tour-da-nang-hoi-an-3n2d");

        assertThat(detail.id()).isEqualTo(1L);
        assertThat(detail.title()).isEqualTo("Tour Đà Nẵng - Hội An 3N2Đ");
    }

    @Test
    void getTourMethods_throwTourNotFoundWhenMissing() {
        when(tourRepository.findById(99L)).thenReturn(Optional.empty());
        when(tourRepository.findBySlug("missing-slug")).thenReturn(Optional.empty());
        when(tourRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> tourService.getTourById(99L))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.TOUR_NOT_FOUND);

        assertThatThrownBy(() -> tourService.getTourBySlug("missing-slug"))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.TOUR_NOT_FOUND);

        assertThatThrownBy(() -> tourService.getTourSchedules(99L))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.TOUR_NOT_FOUND);

        assertThatThrownBy(() -> tourService.getTourItineraries(99L))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo(ErrorCode.TOUR_NOT_FOUND);
    }

    @Test
    void getTourSchedulesAndItineraries_returnMappedListsWhenTourExists() {
        TourSchedule schedule = TourSchedule.builder()
                .id(10L)
                .tour(sampleTour)
                .departureDate(LocalDate.of(2027, 3, 1))
                .returnDate(LocalDate.of(2027, 3, 3))
                .maxCapacity(10)
                .bookedSeats(12)
                .heldSeats(0)
                .status("CLOSED")
                .build();
        TourItinerary itinerary = TourItinerary.builder()
                .id(20L)
                .tour(sampleTour)
                .dayNumber(2)
                .title("Ngày 2: Hội An")
                .description("Dạo phố cổ")
                .build();

        when(tourRepository.existsById(1L)).thenReturn(true);
        when(tourScheduleRepository.findByTourIdOrderByDepartureDateAsc(1L)).thenReturn(List.of(schedule));
        when(tourItineraryRepository.findByTourIdOrderByDayNumberAsc(1L)).thenReturn(List.of(itinerary));

        List<TourScheduleResponse> schedules = tourService.getTourSchedules(1L);
        List<TourItineraryResponse> itineraries = tourService.getTourItineraries(1L);

        assertThat(schedules).hasSize(1);
        assertThat(schedules.get(0).availableSeats()).isZero();
        assertThat(itineraries).hasSize(1);
        assertThat(itineraries.get(0).title()).isEqualTo("Ngày 2: Hội An");
    }
}
