package com.vitta.vittaBackend.dose;

import com.vitta.vittaBackend.config.ClockConfig;
import com.vitta.vittaBackend.doselog.DoseLogRepository;
import com.vitta.vittaBackend.treatment.TreatmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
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
    void shouldPurgeOlderThanTwelveMonthsInForeignKeyOrder(CapturedOutput output) {
        doseRetentionService.purgeExpired(1);

        LocalDateTime doseCutoff = LocalDateTime.of(2025, 12, 14, 10, 0);
        LocalDate treatmentCutoff = LocalDate.of(2025, 12, 14);
        InOrder order = inOrder(doseLogRepository, doseRepository, treatmentRepository);
        order.verify(doseLogRepository).deleteExpiredByUser(1, doseCutoff, treatmentCutoff);
        order.verify(doseRepository).deleteExpiredByUser(1, doseCutoff, treatmentCutoff);
        order.verify(treatmentRepository).deleteExpiredByUser(1, treatmentCutoff);
        order.verifyNoMoreInteractions();
        assertFalse(output.getOut().contains("[RETENCAO]"));
    }

    @Test
    @DisplayName("Deve registrar no log quantos registros, doses e tratamentos foram apagados")
    void shouldLogPurgedCounts(CapturedOutput output) {
        when(doseLogRepository.deleteExpiredByUser(eq(1), any(), any())).thenReturn(4);
        when(doseRepository.deleteExpiredByUser(eq(1), any(), any())).thenReturn(6);
        when(treatmentRepository.deleteExpiredByUser(eq(1), any())).thenReturn(1);

        doseRetentionService.purgeExpired(1);

        assertTrue(output.getOut().contains(
                "[RETENCAO] - Dados com mais de 12 meses apagados | userId=1 doseLogs=4 doses=6 treatments=1"));
    }
}
