package com.vitta.vittaBackend.medicationcatalog;

import com.vitta.vittaBackend.medicationcatalog.dto.MedicationSuggestionDTOResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Usa o arquivo real do catálogo, para acusar também um arquivo gerado com problema. */
class MedicationCatalogServiceTest {

    private static MedicationCatalogService service;

    @BeforeAll
    static void loadCatalog() {
        service = new MedicationCatalogService();
    }

    private static List<String> names(String query) {
        return service.search(query).stream().map(MedicationSuggestionDTOResponse::name).toList();
    }

    @Test
    @DisplayName("Deve sugerir o medicamento com o princípio ativo")
    void shouldSuggestWithActiveIngredient() {
        assertEquals(new MedicationSuggestionDTOResponse("Losartana Potássica", "losartana potássica"),
                service.search("losart").get(0));
    }

    @Test
    @DisplayName("Não deve diferenciar acentos, maiúsculas nem espaços")
    void shouldIgnoreAccentsAndCase() {
        List<String> expected = names("losartana potássica");

        assertFalse(expected.isEmpty());
        assertEquals(expected, names("  LOSARTANA   POTASSICA "));
    }

    @Test
    @DisplayName("Deve trazer antes os medicamentos simples mais comuns")
    void shouldRankMostCommonFirst() {
        assertTrue(names("dipi").get(0).startsWith("Dipirona"));
        assertEquals("Paracetamol", names("paracet").get(0));
    }

    @Test
    @DisplayName("Deve trazer os nomes que começam com o texto antes dos que só têm uma palavra com ele")
    void shouldRankPrefixBeforeOtherWords() {
        List<String> result = names("losartana");

        int combination = result.indexOf("Besilato de Anlodipino + Losartana Potássica");
        assertTrue(combination > 0);
        assertTrue(result.subList(0, combination).stream().allMatch(name -> name.startsWith("Losartana")));
        assertTrue(result.subList(combination, result.size()).stream().noneMatch(name -> name.startsWith("Losartana")));
    }

    @Test
    @DisplayName("Deve limitar a 10 sugestões")
    void shouldLimitResults() {
        assertEquals(10, names("cloridrato").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "a", "+", "xyzxyz", "%"})
    @DisplayName("Deve devolver lista vazia para texto curto ou sem resultado")
    void shouldReturnEmpty(String query) {
        assertTrue(service.search(query).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Glifage XR", "Puran T4", "AAS", "Novalgina", "Tylenol", "Dorflex", "Rivotril", "Xarelto", "Omeprazol"})
    @DisplayName("Deve encontrar medicamentos conhecidos")
    void shouldFindKnownMedications(String name) {
        assertTrue(names(name).contains(name));
    }

    @Test
    @DisplayName("O arquivo deve ter nomes únicos e caber nas colunas do medicamento")
    void catalogFileShouldBeValid() throws IOException {
        List<String> lines = new ClassPathResource(MedicationCatalogService.CATALOG_FILE)
                .getContentAsString(StandardCharsets.UTF_8).lines().toList();
        Set<String> names = new HashSet<>();

        assertTrue(lines.size() > 5000);
        for (String line : lines) {
            String[] columns = line.split(";", -1);
            assertEquals(2, columns.length, line);
            assertFalse(columns[0].isBlank(), line);
            assertTrue(columns[0].length() <= 100 && columns[1].length() <= 100, line);
            assertFalse(line.contains("\uFFFD") || line.contains("&#"), line);
            assertTrue(names.add(columns[0].toLowerCase()), line);
        }
    }
}
