package com.vitta.vittaBackend.treatment;

import com.vitta.vittaBackend.config.ApiErrorResponses;
import com.vitta.vittaBackend.security.support.UserDetailsImpl;
import com.vitta.vittaBackend.treatment.dto.TreatmentDTORequest;
import com.vitta.vittaBackend.treatment.dto.TreatmentDTOResponse;
import com.vitta.vittaBackend.treatment.dto.TreatmentUpdateDTORequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/treatments")
@Tag(name = "Tratamento", description = "Tratamentos do usuário logado; cada tratamento gera as suas doses.")
public class TreatmentController {

    private final TreatmentService treatmentService;

    public TreatmentController(TreatmentService treatmentService) {
        this.treatmentService = treatmentService;
    }

    @GetMapping
    @Operation(summary = "Listar meus tratamentos", description = "Ativos e encerrados, pela data de início. Excluídos não aparecem.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de tratamentos.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            array = @ArraySchema(schema = @Schema(implementation = TreatmentDTOResponse.class)))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<List<TreatmentDTOResponse>> list(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(treatmentService.list(userDetails.getUserId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar um tratamento")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tratamento encontrado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = TreatmentDTOResponse.class))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.TREATMENT_NOT_FOUND)
    })
    public ResponseEntity<TreatmentDTOResponse> get(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(treatmentService.get(id, userDetails.getUserId()));
    }

    @PostMapping
    @Operation(summary = "Cadastrar tratamento",
            description = "Gera as doses de agora (ou do início, se for futuro) até o fim do dia de término. "
                    + "`INTERVAL`: a cada `intervalHours` horas a partir de `firstDoseTime` (padrão 08:00) no dia de início. "
                    + "`FIXED_TIMES`: nos horários de `times`, todo dia. Duração máxima de 1 ano.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Tratamento cadastrado e doses geradas.",
                    headers = @Header(name = "Location", description = "/api/treatments/{id}"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = TreatmentDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.MEDICATION_NOT_FOUND),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.TREATMENT_SCHEDULE)
    })
    public ResponseEntity<TreatmentDTOResponse> create(
            @RequestBody @Valid TreatmentDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        TreatmentDTOResponse treatment = treatmentService.create(userDetails.getUserId(), request);
        return ResponseEntity.created(URI.create("/api/treatments/" + treatment.id())).body(treatment);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Atualizar tratamento",
            description = "Campos não enviados ficam como estão; o medicamento não muda. Se a agenda mudar (datas, frequência, "
                    + "intervalo, horários), as doses pendentes futuras são trocadas; doses passadas não são tocadas. "
                    + "Só tratamento ativo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tratamento atualizado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = TreatmentDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.TREATMENT_NOT_FOUND),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.TREATMENT_UPDATE_REJECTED)
    })
    public ResponseEntity<TreatmentDTOResponse> update(
            @PathVariable Integer id,
            @RequestBody @Valid TreatmentUpdateDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(treatmentService.update(id, userDetails.getUserId(), request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir tratamento", description = "Exclusão lógica. Apaga as doses pendentes futuras; doses passadas e histórico ficam.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Tratamento excluído."),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.TREATMENT_NOT_FOUND)
    })
    public ResponseEntity<Void> delete(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        treatmentService.delete(id, userDetails.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/complete")
    @Operation(summary = "Encerrar tratamento", description = "Encerra antes do fim: apaga as doses pendentes futuras e o tratamento fica `COMPLETED`.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Tratamento encerrado."),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.TREATMENT_NOT_FOUND),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.TREATMENT_NOT_ACTIVE)
    })
    public ResponseEntity<Void> complete(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        treatmentService.complete(id, userDetails.getUserId());
        return ResponseEntity.noContent().build();
    }
}
