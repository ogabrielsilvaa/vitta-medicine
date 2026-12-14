package com.vitta.vittaBackend.service.report;

import com.vitta.vittaBackend.enums.medication.UnitOfMeasure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DoseReportPdfRendererTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);
    private static final LocalDateTime GENERATED_AT = LocalDateTime.of(2026, 12, 15, 10, 30);

    private final DoseReportPdfRenderer renderer = new DoseReportPdfRenderer();

    private record Pdf(int pages, String text) {
    }

    private static Pdf read(byte[] bytes) throws Exception {
        try (PdfReader reader = new PdfReader(bytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append('\n');
            }
            return new Pdf(reader.getNumberOfPages(), text.toString().replaceAll("\\s+", " "));
        }
    }

    private static DoseReport report(List<DoseReport.Day> days, List<DoseReport.ActiveTreatment> active) {
        DoseReport.Totals totals = new DoseReport.Totals(3, 2, 1, 1);
        List<DoseReport.TreatmentSummary> treatments = days.isEmpty() ? List.of()
                : List.of(new DoseReport.TreatmentSummary("Losartana 50 mg (Pressão)", new BigDecimal("1.5"), UnitOfMeasure.TABLETS, totals));
        return new DoseReport("Maria da Silva", FROM, TO, GENERATED_AT,
                days.isEmpty() ? new DoseReport.Totals(0, 0, 0, 0) : totals, treatments, days, active);
    }

    private static DoseReport.Day day(LocalDate date) {
        return new DoseReport.Day(date, List.of(
                new DoseReport.Entry(LocalTime.of(8, 0), "Losartana 50 mg (Pressão)", new BigDecimal("1.5"), UnitOfMeasure.TABLETS,
                        date.atTime(8, 5), false, "Depois do café"),
                new DoseReport.Entry(LocalTime.of(14, 0), "Losartana 50 mg (Pressão)", new BigDecimal("1.5"), UnitOfMeasure.TABLETS,
                        date.atTime(17, 0), true, null),
                new DoseReport.Entry(LocalTime.of(20, 0), "Losartana 50 mg (Pressão)", new BigDecimal("1.5"), UnitOfMeasure.TABLETS,
                        null, false, null)));
    }

    @Test
    @DisplayName("PDF traz cabeçalho, resumo, medicamentos em uso e doses dia a dia em português")
    void shouldRenderAllSections() throws Exception {
        DoseReport report = report(List.of(day(LocalDate.of(2026, 12, 14))), List.of(
                new DoseReport.ActiveTreatment("Losartana 50 mg (Pressão)", BigDecimal.ONE, UnitOfMeasure.TABLETS,
                        "Às 08:00, 14:00 e 20:00", LocalDate.of(2027, 1, 14), "Tomar com água")));

        Pdf pdf = read(renderer.render(report));

        assertTrue(pdf.text().contains("Relatório de medicamentos"));
        assertTrue(pdf.text().contains("Paciente: Maria da Silva"));
        assertTrue(pdf.text().contains("Período: 01/12/2026 a 31/12/2026"));
        assertTrue(pdf.text().contains("Gerado em 15/12/2026 às 10:30"));
        assertTrue(pdf.text().contains("2 de 3 doses previstas foram tomadas (67% de adesão)."), pdf.text());
        assertTrue(pdf.text().contains("Medicamentos em uso"));
        assertTrue(pdf.text().contains("Às 08:00, 14:00 e 20:00"));
        assertTrue(pdf.text().contains("Segunda-feira, 14/12/2026"));
        assertTrue(pdf.text().contains("1,5 comprimido"));
        assertTrue(pdf.text().contains("Tomada às 08:05"));
        assertTrue(pdf.text().contains("Tomada às 17:00 (com atraso)"));
        assertTrue(pdf.text().contains("Esquecida"));
        assertTrue(pdf.text().contains("Depois do café"));
        assertTrue(pdf.text().contains("Página 1 de 1"), pdf.text());
    }

    @Test
    @DisplayName("Relatório longo numera as páginas com o total e repete o cabeçalho da tabela")
    void shouldNumberPagesWithTotal() throws Exception {
        List<DoseReport.Day> days = new ArrayList<>();
        for (LocalDate date = FROM; !date.isAfter(TO); date = date.plusDays(1)) {
            days.add(day(date));
        }

        Pdf pdf = read(renderer.render(report(days, List.of())));

        assertTrue(pdf.pages() > 1);
        assertTrue(pdf.text().contains("Página 1 de " + pdf.pages()), pdf.text());
        assertTrue(pdf.text().contains("Página " + pdf.pages() + " de " + pdf.pages()));
        int headers = pdf.text().split("Horário Medicamento Dose Situação Observação", -1).length - 1;
        assertTrue(headers >= pdf.pages() - 1, "cabeçalho repetido: " + headers);
    }

    @Test
    @DisplayName("Período sem doses gera o PDF com avisos")
    void shouldRenderEmptyReport() throws Exception {
        Pdf pdf = read(renderer.render(report(List.of(), List.of())));

        assertTrue(pdf.text().contains("Nenhuma dose estava prevista neste período até o momento."));
        assertTrue(pdf.text().contains("Nenhum tratamento ativo no momento."));
        assertFalse(pdf.text().contains("Doses dia a dia"));
    }

    @Test
    @DisplayName("Frase do resumo no singular e sem partes vazias")
    void shouldWriteTotalsSentence() {
        assertEquals("1 de 1 dose prevista foi tomada (100% de adesão).",
                DoseReportPdfRenderer.totalsSentence(new DoseReport.Totals(1, 1, 0, 0)));
        assertEquals("1 de 3 doses previstas foram tomadas (33% de adesão). 1 foi tomada com atraso. 2 foram esquecidas.",
                DoseReportPdfRenderer.totalsSentence(new DoseReport.Totals(3, 1, 1, 2)));
    }
}
