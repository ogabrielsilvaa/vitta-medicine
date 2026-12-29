package com.vitta.vittaBackend.medicationcatalog;

import com.vitta.vittaBackend.medicationcatalog.dto.MedicationSuggestionDTOResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.vitta.vittaBackend.shared.TextNormalizer.normalizeSearch;
import static com.vitta.vittaBackend.shared.TextNormalizer.trimToNull;

/**
 * Sugestões de medicamentos para o cadastro, a partir da lista da ANVISA guardada em {@code catalog/medication-catalog.csv}
 * (gerada por {@code scripts/GenerateMedicationCatalog.java}) e mantida em memória. Sem o arquivo, a API não sobe.
 */
@Service
public class MedicationCatalogService {

    private static final Logger log = LoggerFactory.getLogger(MedicationCatalogService.class);

    static final String CATALOG_FILE = "catalog/medication-catalog.csv";
    static final int MIN_QUERY_LENGTH = 2;
    static final int MAX_RESULTS = 10;

    private record Entry(String searchName, MedicationSuggestionDTOResponse suggestion) {
    }

    private final List<Entry> entries;

    public MedicationCatalogService() {
        this.entries = load();
        log.info("[CATALOGO] - Catálogo de medicamentos carregado | medications={}", entries.size());
    }

    /**
     * Primeiro os nomes que começam com o texto, depois os que têm outra palavra começando com ele; em cada grupo vale
     * a ordem do arquivo (simples antes de combinações, mais registrados na ANVISA primeiro). O texto buscado não vai para o log (dado de saúde).
     */
    public List<MedicationSuggestionDTOResponse> search(String query) {
        String text = normalizeSearch(query);
        if (text.length() < MIN_QUERY_LENGTH) {
            return List.of();
        }
        Predicate<Entry> startsWithText = entry -> entry.searchName().startsWith(text);
        Predicate<Entry> hasWordWithText = entry -> entry.searchName().contains(" " + text);
        return Stream.concat(
                        entries.stream().filter(startsWithText),
                        entries.stream().filter(startsWithText.negate().and(hasWordWithText)))
                .limit(MAX_RESULTS)
                .map(Entry::suggestion)
                .toList();
    }

    private static List<Entry> load() {
        try {
            return new ClassPathResource(CATALOG_FILE).getContentAsString(StandardCharsets.UTF_8)
                    .lines()
                    .map(MedicationCatalogService::toEntry)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Catálogo de medicamentos não encontrado: " + CATALOG_FILE, e);
        }
    }

    private static Entry toEntry(String line) {
        String[] columns = line.split(";", 2);
        return new Entry(
                normalizeSearch(columns[0]),
                new MedicationSuggestionDTOResponse(columns[0], trimToNull(columns[1])));
    }
}
