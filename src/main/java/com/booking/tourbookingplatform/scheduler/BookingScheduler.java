package com.booking.tourbookingplatform.scheduler;

import com.booking.tourbookingplatform.entity.Booking;
import com.booking.tourbookingplatform.repository.BookingRepository;
import com.booking.tourbookingplatform.repository.TourScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingScheduler {
    private final BookingRepository bookingRepository;
    private final TourScheduleRepository scheduleRepository;

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void releaseExpireBookings() {
        Instant cutoffTime = Instant.now().minus(15, ChronoUnit.MINUTES);
        List<Booking> expiredBookings = bookingRepository.findByStatusAndCreatedAtBefore("PENDING_PAYMENT", cutoffTime);
        if (expiredBookings.isEmpty()) {
            return;
        }

        for (Booking booking : expiredBookings) {
            int totalSeats = booking.getTotalAdults() + booking.getTotalChildren();
            scheduleRepository.releaseHeldSeatsAtomic(booking.getTourSchedule().getId(), totalSeats);
            booking.setStatus("EXPIRED");
        }

        bookingRepository.saveAll(expiredBookings);
        log.info("Đã hủy và nhả ghế cho {} đơn quá hạn.", expiredBookings.size());

    }
}
