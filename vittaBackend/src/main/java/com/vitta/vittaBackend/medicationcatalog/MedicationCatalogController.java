package com.vitta.vittaBackend.medicationcatalog;

import com.vitta.vittaBackend.config.ApiErrorResponses;
import com.vitta.vittaBackend.medicationcatalog.dto.MedicationSuggestionDTOResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/medication-catalog")
@Tag(name = "Catálogo de medicamentos", description = "Sugestões de nomes para o cadastro de medicamento (dados abertos da ANVISA).")
public class MedicationCatalogController {

    private final MedicationCatalogService medicationCatalogService;

    public MedicationCatalogController(MedicationCatalogService medicationCatalogService) {
        this.medicationCatalogService = medicationCatalogService;
    }

    @GetMapping
    @Operation(summary = "Buscar medicamentos pelo nome", description = "Até 10 sugestões, sem diferenciar acentos nem maiúsculas. "
            + "Com menos de 2 letras, ou sem resultado, a lista vem vazia. O medicamento fora da lista pode ser cadastrado do mesmo jeito.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sugestões, das mais para as menos comuns.",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            array = @ArraySchema(schema = @Schema(implementation = MedicationSuggestionDTOResponse.class)))),
            @ApiResponse(responseCode = "400", ref = ApiErrorResponses.BAD_REQUEST),
            @ApiResponse(responseCode = "401", ref = ApiErrorResponses.UNAUTHORIZED)
    })
    public ResponseEntity<List<MedicationSuggestionDTOResponse>> search(
            @Parameter(description = "Início do nome ou de uma das palavras dele.", example = "losart")
            @RequestParam("q") String query) {
        return ResponseEntity.ok(medicationCatalogService.search(query));
    }
}
