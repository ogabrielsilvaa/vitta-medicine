package com.vitta.vittaBackend.medication;

import com.vitta.vittaBackend.medication.enums.MedicationStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicationRepository extends JpaRepository<Medication, Integer> {

    /** Ordenada pelo nome sem diferenciar maiúsculas. */
    @Query("SELECT m FROM Medication m WHERE m.user.id = :userId AND m.status = :status ORDER BY lower(m.name), m.id")
    List<Medication> findAllByUserIdAndStatusOrderByName(@Param("userId") Integer userId, @Param("status") MedicationStatus status);

    Optional<Medication> findByIdAndUserIdAndStatus(Integer id, Integer userId, MedicationStatus status);

    boolean existsByUserIdAndStatusAndNameIgnoreCase(Integer userId, MedicationStatus status, String name);

    boolean existsByUserIdAndStatusAndNameIgnoreCaseAndIdNot(Integer userId, MedicationStatus status, String name, Integer id);
}
