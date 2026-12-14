package com.vitta.vittaBackend.medication;

import com.vitta.vittaBackend.config.ApiErrorResponses;
import com.vitta.vittaBackend.medication.dto.MedicationDTORequest;
import com.vitta.vittaBackend.medication.dto.MedicationDTOResponse;
import com.vitta.vittaBackend.medication.dto.MedicationUpdateDTORequest;
import com.vitta.vittaBackend.security.support.UserDetailsImpl;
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
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/medications")
@Tag(name = "Medicamento", description = "Biblioteca de medicamentos do usuário logado.")
public class MedicationController {

    private final MedicationService medicationService;

    public MedicationController(MedicationService medicationService) {
        this.medicationService = medicationService;
    }

    @GetMapping
    @Operation(summary = "Listar meus medicamentos", description = "Só os medicamentos não excluídos, em ordem alfabética.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de medicamentos.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            array = @ArraySchema(schema = @Schema(implementation = MedicationDTOResponse.class)))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<List<MedicationDTOResponse>> list(@AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(medicationService.list(userDetails.getUserId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar um medicamento")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Medicamento encontrado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = MedicationDTOResponse.class))),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.MEDICATION_NOT_FOUND)
    })
    public ResponseEntity<MedicationDTOResponse> get(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(medicationService.get(id, userDetails.getUserId()));
    }

    @PostMapping
    @Operation(summary = "Cadastrar medicamento", description = "Princípio ativo e laboratório são opcionais. O nome não pode repetir o de outro medicamento seu (sem diferenciar maiúsculas).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Medicamento cadastrado.",
                    headers = @Header(name = "Location", description = "/api/medications/{id}"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = MedicationDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "409", ref = ApiErrorResponses.MEDICATION_NAME_IN_USE)
    })
    public ResponseEntity<MedicationDTOResponse> create(
            @RequestBody @Valid MedicationDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        MedicationDTOResponse medication = medicationService.create(userDetails.getUserId(), request);
        return ResponseEntity.created(URI.create("/api/medications/" + medication.id())).body(medication);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Atualizar medicamento", description = "Campos não enviados ficam como estão. Princípio ativo e laboratório enviados em branco são apagados.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Medicamento atualizado.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = MedicationDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.VALIDATION),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.MEDICATION_NOT_FOUND),
            @ApiResponse(responseCode = "409", ref = ApiErrorResponses.MEDICATION_NAME_IN_USE)
    })
    public ResponseEntity<MedicationDTOResponse> update(
            @PathVariable Integer id,
            @RequestBody @Valid MedicationUpdateDTORequest request,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(medicationService.update(id, userDetails.getUserId(), request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Excluir medicamento", description = "Exclusão lógica. Não é permitida enquanto o medicamento estiver num tratamento ativo.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Medicamento excluído."),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.MEDICATION_NOT_FOUND),
            @ApiResponse(responseCode = "409", ref = ApiErrorResponses.MEDICATION_IN_ACTIVE_TREATMENT)
    })
    public ResponseEntity<Void> delete(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        medicationService.delete(id, userDetails.getUserId());
        return ResponseEntity.noContent().build();
    }

    @PutMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Enviar ou trocar a foto do medicamento", description = "Multipart com a parte `photo`: JPG, PNG ou WebP, até 5 MB. A foto anterior é apagada.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Foto salva; `photoUrl` traz a URL assinada da nova foto.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = MedicationDTOResponse.class))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.BAD_REQUEST),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.MEDICATION_NOT_FOUND),
            @ApiResponse(responseCode = "413", ref = ApiErrorResponses.PHOTO_TOO_LARGE),
            @ApiResponse(responseCode = "415", ref = ApiErrorResponses.PHOTO_UNSUPPORTED),
            @ApiResponse(responseCode = "422", ref = ApiErrorResponses.PHOTO_MISSING)
    })
    public ResponseEntity<MedicationDTOResponse> updatePhoto(
            @PathVariable Integer id,
            @RequestPart("photo") MultipartFile photo,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        return ResponseEntity.ok(medicationService.updatePhoto(id, userDetails.getUserId(), photo));
    }

    @DeleteMapping("/{id}/photo")
    @Operation(summary = "Remover a foto do medicamento", description = "Apaga a foto. Sem foto, não faz nada e responde 204 do mesmo jeito.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Foto removida (ou já não havia foto)."),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED),
            @ApiResponse(responseCode = "404", ref = ApiErrorResponses.MEDICATION_NOT_FOUND)
    })
    public ResponseEntity<Void> removePhoto(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserDetailsImpl userDetails) {
        medicationService.removePhoto(id, userDetails.getUserId());
        return ResponseEntity.noContent().build();
    }
}
