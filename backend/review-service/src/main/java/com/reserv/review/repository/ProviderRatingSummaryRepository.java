package com.reserv.review.repository;

import com.reserv.review.entity.ProviderRatingSummary;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository JPA des notes moyennes par professionnel.
 */
@Repository
public interface ProviderRatingSummaryRepository extends JpaRepository<ProviderRatingSummary, Long> {

    /**
     * Verrouille la note du professionnel pour que deux avis simultanés ne calculent pas une moyenne incomplète.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ProviderRatingSummary s WHERE s.providerId = :providerId")
    Optional<ProviderRatingSummary> findByIdForUpdate(@Param("providerId") Long providerId);
}
