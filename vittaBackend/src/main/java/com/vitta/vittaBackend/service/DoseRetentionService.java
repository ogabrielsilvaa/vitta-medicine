package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.repository.DoseLogRepository;
import com.vitta.vittaBackend.repository.DoseRepository;
import com.vitta.vittaBackend.repository.TreatmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Retenção de 12 meses: apaga de vez as doses, os registros de tomada e os tratamentos (em qualquer status)
 * mais antigos que isso. É a exceção ao soft delete; medicamentos e usuário ficam.
 */
@Service
public class DoseRetentionService {

    static final int RETENTION_MONTHS = 12;

    private final DoseLogRepository doseLogRepository;
    private final DoseRepository doseRepository;
    private final TreatmentRepository treatmentRepository;
    private final Clock clock;

    public DoseRetentionService(
            DoseLogRepository doseLogRepository,
            DoseRepository doseRepository,
            TreatmentRepository treatmentRepository,
            Clock clock) {
        this.doseLogRepository = doseLogRepository;
        this.doseRepository = doseRepository;
        this.treatmentRepository = treatmentRepository;
        this.clock = clock;
    }

    /** Só os dados do usuário; a ordem segue as chaves estrangeiras. */
    @Transactional
    public void purgeExpired(Integer userId) {
        LocalDateTime doseCutoff = LocalDateTime.now(clock).minusMonths(RETENTION_MONTHS);
        LocalDate treatmentCutoff = doseCutoff.toLocalDate();

        doseLogRepository.deleteExpiredByUser(userId, doseCutoff, treatmentCutoff);
        doseRepository.deleteExpiredByUser(userId, doseCutoff, treatmentCutoff);
        treatmentRepository.deleteExpiredByUser(userId, treatmentCutoff);
    }
}
