package com.vitta.vittaBackend.repository;

import com.vitta.vittaBackend.entity.Dose;
import com.vitta.vittaBackend.enums.dose.DoseStatus;
import com.vitta.vittaBackend.enums.treatment.TreatmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DoseRepository extends JpaRepository<Dose, Integer> {

    /** Doses do usuário em {@code [from, to)}, já com tratamento, medicamento e histórico (sem N+1). */
    @Query("SELECT d FROM Dose d JOIN FETCH d.treatment t JOIN FETCH t.medication LEFT JOIN FETCH d.doseLog " +
            "WHERE d.user.id = :userId AND t.status IN :treatmentStatuses " +
            "AND d.scheduledAt >= :from AND d.scheduledAt < :to " +
            "ORDER BY d.scheduledAt ASC, d.id ASC")
    List<Dose> findAllOfUserBetween(
            @Param("userId") Integer userId,
            @Param("treatmentStatuses") Collection<TreatmentStatus> treatmentStatuses,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Query("SELECT d FROM Dose d JOIN FETCH d.treatment t JOIN FETCH t.medication LEFT JOIN FETCH d.doseLog " +
            "WHERE d.treatment.id = :treatmentId ORDER BY d.scheduledAt ASC, d.id ASC")
    List<Dose> findAllByTreatmentIdOrdered(@Param("treatmentId") Integer treatmentId);

    Optional<Dose> findByIdAndUserIdAndTreatmentStatusIn(Integer id, Integer userId, Collection<TreatmentStatus> treatmentStatuses);

    /** Pendentes depois de {@code after}; as que já têm histórico ligado ficam. */
    @Modifying
    @Query("DELETE FROM Dose d WHERE d.treatment.id = :treatmentId AND d.status = :status " +
            "AND d.scheduledAt > :after " +
            "AND NOT EXISTS (SELECT l FROM DoseLog l WHERE l.dose = d)")
    int deleteByTreatmentIdAndStatusAfter(
            @Param("treatmentId") Integer treatmentId,
            @Param("status") DoseStatus status,
            @Param("after") LocalDateTime after);

    long countByTreatmentIdAndStatusAndScheduledAtGreaterThanEqual(Integer treatmentId, DoseStatus status, LocalDateTime from);

    @Query("SELECT d.scheduledAt FROM Dose d WHERE d.treatment.id = :treatmentId AND d.scheduledAt > :after")
    List<LocalDateTime> findTimesByTreatmentIdAfter(
            @Param("treatmentId") Integer treatmentId,
            @Param("after") LocalDateTime after);

    /**
     * Doses de antes de {@code doseCutoff} e todas as dos tratamentos com término antes de {@code treatmentCutoff},
     * mesmo as mais novas (a edição pode deixar doses depois do término). Os registros delas precisam ter sido apagados antes.
     */
    @Modifying
    @Query("DELETE FROM Dose d WHERE d.user.id = :userId AND (d.scheduledAt < :doseCutoff " +
            "OR d.treatment.id IN (SELECT t.id FROM Treatment t WHERE t.user.id = :userId AND t.endDate < :treatmentCutoff))")
    int deleteExpiredByUser(
            @Param("userId") Integer userId,
            @Param("doseCutoff") LocalDateTime doseCutoff,
            @Param("treatmentCutoff") LocalDate treatmentCutoff);
}
