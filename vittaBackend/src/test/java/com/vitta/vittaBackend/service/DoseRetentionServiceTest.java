package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.config.ClockConfig;
import com.vitta.vittaBackend.repository.DoseLogRepository;
import com.vitta.vittaBackend.repository.DoseRepository;
import com.vitta.vittaBackend.repository.TreatmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.mockito.Mockito.inOrder;

@ExtendWith(MockitoExtension.class)
class DoseRetentionServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 14, 10, 0);

    @Mock
    private DoseLogRepository doseLogRepository;

    @Mock
    private DoseRepository doseRepository;

    @Mock
    private TreatmentRepository treatmentRepository;

    private DoseRetentionService doseRetentionService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        doseRetentionService = new DoseRetentionService(doseLogRepository, doseRepository, treatmentRepository, clock);
    }

    @Test
    @DisplayName("Deve apagar só os dados do usuário de mais de 12 meses, na ordem registros → doses → tratamentos")
    void shouldPurgeOlderThanTwelveMonthsInForeignKeyOrder() {
        doseRetentionService.purgeExpired(1);

        LocalDateTime doseCutoff = LocalDateTime.of(2025, 12, 14, 10, 0);
        LocalDate treatmentCutoff = LocalDate.of(2025, 12, 14);
        InOrder order = inOrder(doseLogRepository, doseRepository, treatmentRepository);
        order.verify(doseLogRepository).deleteExpiredByUser(1, doseCutoff, treatmentCutoff);
        order.verify(doseRepository).deleteExpiredByUser(1, doseCutoff, treatmentCutoff);
        order.verify(treatmentRepository).deleteExpiredByUser(1, treatmentCutoff);
        order.verifyNoMoreInteractions();
    }
}
