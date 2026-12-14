package com.vitta.vittaBackend.controller;

import com.vitta.vittaBackend.config.ApiErrorResponses;
import com.vitta.vittaBackend.dto.request.dose.DoseTakeDTORequest;
import com.vitta.vittaBackend.dto.response.dose.DoseDTOResponse;
import com.vitta.vittaBackend.security.UserDetailsImpl;
import com.vitta.vittaBackend.service.DoseReportService;
import com.vitta.vittaBackend.service.DoseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Dose", description = "Doses geradas pelos tratamentos do usuário logado.")
public class DoseController {

    private final DoseService doseService;
    private final DoseReportService doseReportService;

    public DoseController(DoseService doseService, DoseReportService doseReportService) {
        this.doseService = doseService;
        this.doseReportService = doseReportService;
    }

    @GetMapping("/doses")
    @Operation(summary = "Listar minhas doses de um período",
            description = "Doses de `from` a `to` (os dois dias inclusos, no máximo 62 dias), pelo horário. "
                    + "Doses de tratamento excluído não aparecem.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de doses.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            array = @ArraySchema(schema = @Schema(implementation = DoseDTOResponse.class)))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.BAD_REQUEST),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.PERIOD)
    })
    public ResponseEntity<List<DoseDTOResponse>> list(
            @Parameter(example = "2026-12-01") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(example = "2026-12-31") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(doseService.list(userDetails.getUserId(), from, to));
    }

    @GetMapping("/doses/report")
    @Operation(summary = "Baixar o relatório de doses em PDF",
            description = "Relatório de `from` a `to` (os dois dias inclusos, no máximo 62 dias) com o resumo de adesão por tratamento, "
                    + "os medicamentos em uso e as doses dia a dia. Só entram doses tomadas e esquecidas; as futuras e as que ainda "
                    + "estão no prazo de 2 horas ficam de fora. Período sem doses gera o PDF com um aviso.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Arquivo PDF para download.",
                    content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE, schema = @Schema(type = "string", format = "binary"))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.BAD_REQUEST),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.PERIOD)
    })
    public ResponseEntity<byte[]> report(
            @Parameter(example = "2026-12-01") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(example = "2026-12-31") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        byte[] pdf = doseReportService.generatePdf(userDetails.getUserId(), from, to);
        String filename = "vitta-relatorio-" + from + "-a-" + to + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(pdf);
    }

    @GetMapping("/doses/{id}")
    @Operation(summary = "Buscar uma dose")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose encontrada.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = DoseDTOResponse.class))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.DOSE_NOT_FOUND)
    })
    public ResponseEntity<DoseDTOResponse> get(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(doseService.get(id, userDetails.getUserId()));
    }

    @GetMapping("/treatments/{treatmentId}/doses")
    @Operation(summary = "Listar as doses de um tratamento", description = "Todas as doses do tratamento, pelo horário.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de doses.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            array = @ArraySchema(schema = @Schema(implementation = DoseDTOResponse.class)))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.TREATMENT_NOT_FOUND)
    })
    public ResponseEntity<List<DoseDTOResponse>> listByTreatment(
            @PathVariable Integer treatmentId,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(doseService.listByTreatment(treatmentId, userDetails.getUserId()));
    }

    @PatchMapping("/doses/{id}/take")
    @Operation(summary = "Marcar dose como tomada",
            description = "Registra a tomada com a hora atual do servidor e cria o registro no histórico. O corpo é opcional: "
                    + "sem `takenDose`, vale a dose do tratamento. Pode ser feito a partir de 2 horas antes do horário; "
                    + "dose atrasada (`MISSED`) também pode ser tomada. Se era a última dose pendente, o tratamento é encerrado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dose tomada.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = DoseDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.DOSE_NOT_FOUND),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.DOSE_TAKE_REJECTED)
    })
    public ResponseEntity<DoseDTOResponse> take(
            @PathVariable Integer id,
            @RequestBody(required = false) @Valid DoseTakeDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(doseService.take(id, userDetails.getUserId(), request));
    }
}
