package com.vitta.vittaBackend.report.support;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Desenha o {@link DoseReport} em PDF A4. Fonte de 12 pt no corpo e cores com contraste alto;
 * a situação da dose é sempre escrita, nunca indicada só pela cor (o relatório pode ser impresso em preto e branco).
 */
@Component
public class DoseReportPdfRenderer {

    static final String TITLE = "Relatório de medicamentos";

    private static final Color PRIMARY = new Color(14, 111, 122);
    private static final Color DAY_BACKGROUND = new Color(220, 238, 240);
    private static final Color STRIPE = new Color(242, 242, 242);
    private static final Color BORDER = new Color(200, 200, 200);
    private static final Color MISSED = new Color(176, 0, 32);
    private static final Color LATE = new Color(138, 75, 0);
    private static final Color MUTED = new Color(90, 90, 90);

    private static final Font TITLE_FONT = new Font(Font.HELVETICA, 20, Font.BOLD, Color.BLACK);
    private static final Font SECTION_FONT = new Font(Font.HELVETICA, 16, Font.BOLD, PRIMARY);
    private static final Font BODY = new Font(Font.HELVETICA, 12, Font.NORMAL, Color.BLACK);
    private static final Font BODY_BOLD = new Font(Font.HELVETICA, 12, Font.BOLD, Color.BLACK);
    private static final Font HEADER = new Font(Font.HELVETICA, 11, Font.BOLD, Color.WHITE);
    private static final Font MISSED_FONT = new Font(Font.HELVETICA, 12, Font.BOLD, MISSED);
    private static final Font LATE_FONT = new Font(Font.HELVETICA, 12, Font.BOLD, LATE);
    private static final Font MUTED_FONT = new Font(Font.HELVETICA, 12, Font.NORMAL, MUTED);

    private final byte[] logo;

    public DoseReportPdfRenderer() {
        try (InputStream in = getClass().getResourceAsStream("/report/logo_vitta.png")) {
            this.logo = in != null ? in.readAllBytes() : null;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível ler o logo do relatório.", e);
        }
    }

    public byte[] render(DoseReport report) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 40, 40, 40, 56);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new Footer());
            document.addTitle(TITLE);
            document.addSubject("Doses de " + ReportFormat.date(report.from()) + " a " + ReportFormat.date(report.to()));
            document.addAuthor("Vitta");
            document.addCreator("Vitta");
            document.open();

            addHeader(document, report);
            addSummary(document, report);
            addActiveTreatments(document, report);
            addDays(document, report);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao gerar o relatório em PDF.", e);
        }
    }

    private void addHeader(Document document, DoseReport report) throws Exception {
        PdfPTable header = new PdfPTable(logo != null ? new float[]{1, 6} : new float[]{1});
        header.setWidthPercentage(100);

        if (logo != null) {
            Image image = Image.getInstance(logo);
            image.scaleToFit(56, 48);
            PdfPCell logoCell = new PdfPCell(image, false);
            logoCell.setBorder(Rectangle.NO_BORDER);
            logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            header.addCell(logoCell);
        }

        PdfPCell text = new PdfPCell();
        text.setBorder(Rectangle.NO_BORDER);
        text.addElement(new Paragraph(TITLE, TITLE_FONT));
        text.addElement(labeled("Paciente: ", report.patientName()));
        text.addElement(labeled("Período: ", ReportFormat.date(report.from()) + " a " + ReportFormat.date(report.to())));
        text.addElement(new Paragraph("Gerado em " + ReportFormat.date(report.generatedAt().toLocalDate())
                + " às " + ReportFormat.time(report.generatedAt()), MUTED_FONT));
        header.addCell(text);

        document.add(header);
    }

    private void addSummary(Document document, DoseReport report) throws Exception {
        document.add(section("Resumo do período"));

        DoseReport.Totals totals = report.totals();
        if (totals.expected() == 0) {
            document.add(new Paragraph("Nenhuma dose estava prevista neste período até o momento.", BODY));
            return;
        }

        document.add(new Paragraph(totalsSentence(totals), BODY));

        PdfPTable table = table(new float[]{3.4f, 2.2f, 1.2f, 1.2f, 1.2f, 1.3f, 1.1f},
                "Medicamento", "Dose", "Previstas", "Tomadas", "Com atraso", "Esquecidas", "Adesão");
        int row = 0;
        for (DoseReport.TreatmentSummary summary : report.treatments()) {
            Color background = stripe(row++);
            DoseReport.Totals t = summary.totals();
            table.addCell(cell(summary.label(), BODY, background));
            table.addCell(cell(ReportFormat.dose(summary.dosage(), summary.unit()), BODY, background));
            table.addCell(number(t.expected(), BODY, background));
            table.addCell(number(t.taken(), BODY, background));
            table.addCell(number(t.late(), t.late() > 0 ? LATE_FONT : BODY, background));
            table.addCell(number(t.missed(), t.missed() > 0 ? MISSED_FONT : BODY, background));
            table.addCell(centered(t.adherencePercent() + "%", BODY_BOLD, background));
        }
        document.add(table);
    }

    static String totalsSentence(DoseReport.Totals totals) {
        StringBuilder text = new StringBuilder()
                .append(totals.taken()).append(" de ").append(totals.expected())
                .append(totals.expected() == 1 ? " dose prevista foi tomada" : " doses previstas foram tomadas")
                .append(" (").append(totals.adherencePercent()).append("% de adesão).");
        if (totals.late() > 0) {
            text.append(' ').append(totals.late()).append(totals.late() == 1 ? " foi tomada com atraso." : " foram tomadas com atraso.");
        }
        if (totals.missed() > 0) {
            text.append(' ').append(totals.missed()).append(totals.missed() == 1 ? " foi esquecida." : " foram esquecidas.");
        }
        return text.toString();
    }

    private void addActiveTreatments(Document document, DoseReport report) throws Exception {
        document.add(section("Medicamentos em uso"));
        if (report.activeTreatments().isEmpty()) {
            document.add(new Paragraph("Nenhum tratamento ativo no momento.", BODY));
            return;
        }

        PdfPTable table = table(new float[]{3.2f, 2.2f, 2.6f, 1.6f, 3.4f}, "Medicamento", "Dose", "Horários", "Até", "Instruções");
        int row = 0;
        for (DoseReport.ActiveTreatment treatment : report.activeTreatments()) {
            Color background = stripe(row++);
            table.addCell(cell(treatment.label(), BODY, background));
            table.addCell(cell(ReportFormat.dose(treatment.dosage(), treatment.unit()), BODY, background));
            table.addCell(cell(treatment.schedule(), BODY, background));
            table.addCell(cell(ReportFormat.date(treatment.endDate()), BODY, background));
            table.addCell(cell(treatment.instructions() != null ? treatment.instructions() : "", BODY, background));
        }
        document.add(table);
    }

    private void addDays(Document document, DoseReport report) throws Exception {
        if (report.days().isEmpty()) {
            return;
        }
        document.add(section("Doses dia a dia"));

        PdfPTable table = table(new float[]{1.3f, 3.2f, 2.2f, 2.8f, 3.0f}, "Horário", "Medicamento", "Dose", "Situação", "Observação");
        for (DoseReport.Day day : report.days()) {
            PdfPCell dayCell = cell(ReportFormat.dayTitle(day.date()), BODY_BOLD, DAY_BACKGROUND);
            dayCell.setColspan(5);
            table.addCell(dayCell);

            int row = 0;
            for (DoseReport.Entry entry : day.entries()) {
                Color background = stripe(row++);
                table.addCell(cell(entry.scheduledTime().toString(), BODY, background));
                table.addCell(cell(entry.label(), BODY, background));
                table.addCell(cell(ReportFormat.dose(entry.dose(), entry.unit()), BODY, background));
                table.addCell(situation(entry, day, background));
                table.addCell(cell(entry.notes() != null ? entry.notes() : "", BODY, background));
            }
        }
        document.add(table);
    }

    private static PdfPCell situation(DoseReport.Entry entry, DoseReport.Day day, Color background) {
        if (entry.takenAt() == null) {
            return cell("Esquecida", MISSED_FONT, background);
        }
        String taken = ReportFormat.takenAt(entry.takenAt(), day.date());
        return entry.late()
                ? cell(taken + " (com atraso)", LATE_FONT, background)
                : cell(taken, BODY, background);
    }

    private static Paragraph section(String title) {
        Paragraph paragraph = new Paragraph(title, SECTION_FONT);
        paragraph.setSpacingBefore(18);
        paragraph.setSpacingAfter(6);
        return paragraph;
    }

    private static Paragraph labeled(String label, String value) {
        Paragraph paragraph = new Paragraph();
        paragraph.add(new Phrase(label, BODY_BOLD));
        paragraph.add(new Phrase(value, BODY));
        return paragraph;
    }

    /** Tabela com o cabeçalho repetido em cada página. */
    private static PdfPTable table(float[] widths, String... headers) throws Exception {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, HEADER));
            cell.setBackgroundColor(PRIMARY);
            cell.setBorderColor(BORDER);
            cell.setPadding(6);
            cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            table.addCell(cell);
        }
        table.setHeaderRows(1);
        return table;
    }

    private static PdfPCell cell(String text, Font font, Color background) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(background);
        cell.setBorderColor(BORDER);
        cell.setPadding(6);
        return cell;
    }

    private static PdfPCell centered(String text, Font font, Color background) {
        PdfPCell cell = cell(text, font, background);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        return cell;
    }

    private static PdfPCell number(int value, Font font, Color background) {
        return centered(String.valueOf(value), font, background);
    }

    private static Color stripe(int row) {
        return row % 2 == 0 ? Color.WHITE : STRIPE;
    }

    /** Rodapé "Vitta — Relatório de medicamentos" e "Página X de Y". */
    private static final class Footer extends PdfPageEventHelper {

        private static final float SIZE = 9;
        private BaseFont font;
        private PdfTemplate total;

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            try {
                font = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            total = writer.getDirectContent().createTemplate(30, SIZE + 2);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            float y = document.bottom() - 24;
            String page = "Página " + writer.getPageNumber() + " de ";
            float pageX = document.right() - font.getWidthPoint(page + "000", SIZE);

            canvas.saveState();
            canvas.setColorFill(MUTED);
            canvas.beginText();
            canvas.setFontAndSize(font, SIZE);
            canvas.setTextMatrix(document.left(), y);
            canvas.showText("Vitta — " + TITLE);
            canvas.setTextMatrix(pageX, y);
            canvas.showText(page);
            canvas.endText();
            canvas.addTemplate(total, pageX + font.getWidthPoint(page, SIZE), y);
            canvas.restoreState();
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            total.beginText();
            total.setColorFill(MUTED);
            total.setFontAndSize(font, SIZE);
            total.setTextMatrix(0, 0);
            total.showText(String.valueOf(writer.getPageNumber() - 1));
            total.endText();
        }
    }
}
