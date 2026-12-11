package com.booking.tourbookingplatform.repository;

import com.booking.tourbookingplatform.entity.Tour;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface TourRepository extends JpaRepository<Tour, Long> {
    Optional<Tour> findBySlug(String slug);

    @Query("""
            SELECT t FROM Tour t
            WHERE (:keyword = ''
                   OR LOWER(t.title) LIKE CONCAT('%', :keyword, '%')
                   OR LOWER(t.departureLocation) LIKE CONCAT('%', :keyword, '%'))
              AND (:tourType = '' OR LOWER(t.tourType) = :tourType)
              AND (:departureLocation = '' OR LOWER(t.departureLocation) LIKE CONCAT('%', :departureLocation, '%'))
              AND (:minPrice IS NULL OR t.basePrice >= :minPrice)
              AND (:maxPrice IS NULL OR t.basePrice <= :maxPrice)
            """)
    Page<Tour> searchTours(
            @Param("keyword") String keyword,
            @Param("tourType") String tourType,
            @Param("departureLocation") String departureLocation,
            @Param("minPrice") BigDecimal minPrice,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable
    );
}
