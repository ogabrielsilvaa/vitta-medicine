package com.vitta.vittaBackend.service;

import com.vitta.vittaBackend.dto.response.doselog.DoseLogDTOResponse;
import com.vitta.vittaBackend.dto.response.treatment.TreatmentSummaryDTOResponse;
import com.vitta.vittaBackend.entity.DoseLog;
import com.vitta.vittaBackend.entity.Treatment;
import com.vitta.vittaBackend.exception.ResourceNotFoundException;
import com.vitta.vittaBackend.repository.DoseLogRepository;
import org.openpdf.text.*;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/**
 * Consulta do histórico de doses tomadas. Os registros nascem só no take da dose; os de tratamento excluído não aparecem.
 */
@Service
public class DoseLogService {

    static final String NOT_FOUND = "Registro de dose tomada não encontrado.";

    private final DoseLogRepository doseLogRepository;
    private final MedicationService medicationService;
    private final Clock clock;

    public DoseLogService(DoseLogRepository doseLogRepository, MedicationService medicationService, Clock clock) {
        this.doseLogRepository = doseLogRepository;
        this.medicationService = medicationService;
        this.clock = clock;
    }

    /**
     * Registros tomados de {@code from} a {@code to}, os dois dias inclusos, pela hora da tomada.
     *
     * @throws com.vitta.vittaBackend.exception.BusinessRuleException se o período estiver invertido ou passar de 62 dias
     */
    public List<DoseLogDTOResponse> list(Integer userId, LocalDate from, LocalDate to) {
        PeriodValidation.check(from, to);
        return findBetween(userId, from, to).stream()
                .map(this::toResponse)
                .toList();
    }

    public DoseLogDTOResponse get(Integer doseLogId, Integer userId) {
        return doseLogRepository.findVisible(doseLogId, userId, TreatmentService.VISIBLE)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
    }

    /** PDF com os registros do mês atual. Ainda não exposto por rota. */
    public byte[] generateMonthlyPdf(Integer userId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate firstDay = today.withDayOfMonth(1);
        List<DoseLog> logs = findBetween(userId, firstDay, firstDay.plusMonths(1).minusDays(1));

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();

            String monthName = today.getMonth().getDisplayName(TextStyle.FULL, Locale.of("pt", "BR"));
            String titleText = String.format("Relatório de Medicamentos - %s/%d",
                    monthName.substring(0, 1).toUpperCase() + monthName.substring(1), today.getYear());

            Paragraph title = new Paragraph(titleText, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Color.BLACK));
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            document.add(Chunk.NEWLINE);

            if (logs.isEmpty()) {
                Paragraph notice = new Paragraph("Nenhum medicamento foi registrado como tomado neste mês.",
                        FontFactory.getFont(FontFactory.HELVETICA, 12, Color.GRAY));
                notice.setAlignment(Element.ALIGN_CENTER);
                notice.setSpacingBefore(20f);
                document.add(notice);
                document.close();
                return out.toByteArray();
            }

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{2.5f, 2.5f, 1.0f, 1.5f, 2.5f});

            for (String header : new String[]{"Tratamento", "Medicamento", "Dose", "Data/Hora", "Observação"}) {
                PdfPCell cell = new PdfPCell(new Phrase(header, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.WHITE)));
                cell.setBackgroundColor(new Color(28, 189, 207));
                cell.setPadding(5);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell);
            }

            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM HH:mm");
            Font dataFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

            for (DoseLog log : logs) {
                Treatment treatment = log.getDose().getTreatment();
                table.addCell(new Phrase(treatment.getName(), dataFont));
                table.addCell(new Phrase(treatment.getMedication().getName(), dataFont));
                table.addCell(new Phrase(log.getTakenDose().stripTrailingZeros().toPlainString(), dataFont));
                table.addCell(new Phrase(log.getTakenAt().format(formatter), dataFont));
                table.addCell(new Phrase(log.getNotes() != null ? log.getNotes() : "-", dataFont));
            }

            document.add(table);
            document.close();
            return out.toByteArray();

        } catch (Exception e) {
            throw new IllegalStateException("Erro ao gerar o relatório em PDF.", e);
        }
    }

    private List<DoseLog> findBetween(Integer userId, LocalDate from, LocalDate to) {
        return doseLogRepository.findAllOfUserBetween(
                userId, TreatmentService.VISIBLE, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }

    private DoseLogDTOResponse toResponse(DoseLog log) {
        Treatment treatment = log.getDose().getTreatment();
        return DoseLogDTOResponse.of(log,
                TreatmentSummaryDTOResponse.of(treatment, medicationService.toSummary(treatment.getMedication())));
    }
}
