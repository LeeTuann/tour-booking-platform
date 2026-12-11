package com.booking.tourbookingplatform.repository;

import com.booking.tourbookingplatform.entity.TourItinerary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TourItineraryRepository extends JpaRepository<TourItinerary, Long> {
    List<TourItinerary> findByTourIdOrderByDayNumberAsc(Long tourId);
}
