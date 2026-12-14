package com.vitta.vittaBackend.repository;

import com.vitta.vittaBackend.entity.DoseLog;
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
public interface DoseLogRepository extends JpaRepository<DoseLog, Integer> {

    /** Registros do usuário tomados em {@code [from, to)}, já com dose, tratamento e medicamento (sem N+1). */
    @Query("SELECT l FROM DoseLog l JOIN FETCH l.dose d JOIN FETCH d.treatment t JOIN FETCH t.medication " +
            "WHERE l.user.id = :userId AND t.status IN :treatmentStatuses " +
            "AND l.takenAt >= :from AND l.takenAt < :to " +
            "ORDER BY l.takenAt ASC, l.id ASC")
    List<DoseLog> findAllOfUserBetween(
            @Param("userId") Integer userId,
            @Param("treatmentStatuses") Collection<TreatmentStatus> treatmentStatuses,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Query("SELECT l FROM DoseLog l JOIN FETCH l.dose d JOIN FETCH d.treatment t JOIN FETCH t.medication " +
            "WHERE l.id = :id AND l.user.id = :userId AND t.status IN :treatmentStatuses")
    Optional<DoseLog> findVisible(
            @Param("id") Integer id,
            @Param("userId") Integer userId,
            @Param("treatmentStatuses") Collection<TreatmentStatus> treatmentStatuses);

    /** Registros das doses que {@link DoseRepository#deleteExpiredByUser} apaga, com os mesmos cortes. */
    @Modifying
    @Query("DELETE FROM DoseLog l WHERE l.user.id = :userId AND l.dose.id IN (" +
            "SELECT d.id FROM Dose d WHERE d.user.id = :userId AND (d.scheduledAt < :doseCutoff " +
            "OR d.treatment.id IN (SELECT t.id FROM Treatment t WHERE t.user.id = :userId AND t.endDate < :treatmentCutoff)))")
    int deleteExpiredByUser(
            @Param("userId") Integer userId,
            @Param("doseCutoff") LocalDateTime doseCutoff,
            @Param("treatmentCutoff") LocalDate treatmentCutoff);
}
