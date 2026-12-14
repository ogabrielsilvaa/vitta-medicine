package com.vitta.vittaBackend.controller;

import com.vitta.vittaBackend.config.ApiErrorResponses;
import com.vitta.vittaBackend.dto.response.doselog.DoseLogDTOResponse;
import com.vitta.vittaBackend.security.UserDetailsImpl;
import com.vitta.vittaBackend.service.DoseLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/dose-logs")
@Tag(name = "Histórico", description = "Doses tomadas pelo usuário logado. Os registros são criados ao marcar a dose como tomada.")
public class DoseLogController {

    private final DoseLogService doseLogService;

    public DoseLogController(DoseLogService doseLogService) {
        this.doseLogService = doseLogService;
    }

    @GetMapping
    @Operation(summary = "Listar minhas doses tomadas num período",
            description = "Registros tomados de `from` a `to` (os dois dias inclusos, no máximo 62 dias), pela hora da tomada. "
                    + "Registros de tratamento excluído não aparecem.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de registros.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            array = @ArraySchema(schema = @Schema(implementation = DoseLogDTOResponse.class)))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.BAD_REQUEST),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.PERIOD)
    })
    public ResponseEntity<List<DoseLogDTOResponse>> list(
            @Parameter(example = "2026-12-01") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(example = "2026-12-31") @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(doseLogService.list(userDetails.getUserId(), from, to));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar um registro de dose tomada")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Registro encontrado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = DoseLogDTOResponse.class))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.DOSE_LOG_NOT_FOUND)
    })
    public ResponseEntity<DoseLogDTOResponse> get(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(doseLogService.get(id, userDetails.getUserId()));
    }
}
