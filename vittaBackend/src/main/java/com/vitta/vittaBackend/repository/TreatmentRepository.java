package com.vitta.vittaBackend.repository;

import com.vitta.vittaBackend.entity.Treatment;
import com.vitta.vittaBackend.enums.treatment.TreatmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TreatmentRepository extends JpaRepository<Treatment, Integer> {

    List<Treatment> findAllByUserIdAndStatusInOrderByStartDateAscIdAsc(Integer userId, Collection<TreatmentStatus> statuses);

    Optional<Treatment> findByIdAndUserIdAndStatusIn(Integer id, Integer userId, Collection<TreatmentStatus> statuses);

    boolean existsByIdAndUserId(Integer id, Integer userId);

    boolean existsByMedicationIdAndStatus(Integer medicationId, TreatmentStatus status);

    /** Em qualquer status. As doses deles precisam ter sido apagadas antes. */
    @Modifying
    @Query("DELETE FROM Treatment t WHERE t.user.id = :userId AND t.endDate < :cutoff")
    int deleteExpiredByUser(@Param("userId") Integer userId, @Param("cutoff") LocalDate cutoff);
}
