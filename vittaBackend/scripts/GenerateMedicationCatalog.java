import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gera {@code src/main/resources/catalog/medication-catalog.csv} a partir dos dados abertos da ANVISA.
 * Rodar à mão, na pasta {@code vittaBackend}: {@code java scripts/GenerateMedicationCatalog.java [csv já baixado]}.
 * Primeiro os medicamentos simples e depois as combinações ("A + B"), cada grupo do mais para o menos registrado na
 * ANVISA; a busca da API usa essa ordem como relevância.
 */
public class GenerateMedicationCatalog {

    private static final URI SOURCE = URI.create("https://dados.anvisa.gov.br/dados/DADOS_ABERTOS_MEDICAMENTOS.csv");
    private static final Path OUTPUT = Path.of("src/main/resources/catalog/medication-catalog.csv");
    private static final int TEXT_MAX = 100;
    private static final int MIN_NAMES = 5000;

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Pattern HTML_CODE = Pattern.compile("&#(\\d+);");
    private static final Set<String> CONNECTORS = Set.of("de", "da", "do", "das", "dos", "e", "com", "para", "em");

    private static final class Entry {
        int records;
        final Map<String, Integer> names = new HashMap<>();
        final Map<String, Integer> activeIngredients = new HashMap<>();
    }

    private record Line(int records, String name, String activeIngredient) {
        boolean isCombination() {
            return name.contains(" + ");
        }
    }

    public static void main(String[] args) throws Exception {
        if (!Files.isDirectory(Path.of("src/main/resources"))) {
            throw new IllegalStateException("Rode o script na pasta vittaBackend.");
        }
        byte[] csv = args.length > 0 ? Files.readAllBytes(Path.of(args[0])) : download();
        List<Line> lines = summarize(parse(new String(csv, Charset.forName("windows-1252"))));
        if (lines.size() < MIN_NAMES) {
            throw new IllegalStateException("Só " + lines.size() + " nomes: a base da ANVISA pode ter mudado. O catálogo atual foi mantido.");
        }

        StringBuilder output = new StringBuilder();
        for (Line line : lines) {
            output.append(line.name()).append(';').append(line.activeIngredient()).append('\n');
        }
        Files.createDirectories(OUTPUT.getParent());
        Files.writeString(OUTPUT, output);
        System.out.println(lines.size() + " medicamentos gravados em " + OUTPUT);
    }

    private static byte[] download() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(SOURCE).timeout(Duration.ofMinutes(10)).build();
        HttpResponse<byte[]> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("A ANVISA respondeu " + response.statusCode());
        }
        return response.body();
    }

    private static List<Line> summarize(List<List<String>> rows) {
        List<String> header = rows.get(0);
        int name = column(header, "NOME_PRODUTO");
        int category = column(header, "CATEGORIA_REGULATORIA");
        int status = column(header, "SITUACAO_REGISTRO");
        int activeIngredient = column(header, "PRINCIPIO_ATIVO");

        Map<String, Entry> entries = new HashMap<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            if (row.size() != header.size() || !row.get(status).equals("Ativo") || isHospitalOnly(row.get(category))) {
                continue;
            }
            String productName = clean(row.get(name));
            if (productName.isEmpty() || productName.length() > TEXT_MAX || isBroken(productName)) {
                continue;
            }
            Entry entry = entries.computeIfAbsent(key(productName), k -> new Entry());
            entry.records++;
            entry.names.merge(productName, 1, Integer::sum);
            String ingredient = clean(row.get(activeIngredient));
            if (!ingredient.isEmpty() && !isBroken(ingredient)) {
                entry.activeIngredients.merge(ingredient, 1, Integer::sum);
            }
        }

        return entries.values().stream()
                .map(entry -> new Line(entry.records, displayName(bestSpelling(entry.names)), activeIngredient(entry)))
                .sorted(Comparator.comparing(Line::isCombination)
                        .thenComparing(Comparator.comparingInt(Line::records).reversed())
                        .thenComparing(Line::name))
                .toList();
    }

    private static int column(List<String> header, String name) {
        int index = header.indexOf(name);
        if (index < 0) {
            throw new IllegalStateException("Coluna " + name + " não encontrada: a base da ANVISA mudou. O catálogo atual foi mantido.");
        }
        return index;
    }

    /** CSV com {@code ;}, em que campos entre aspas podem conter o separador e quebras de linha. */
    private static List<List<String>> parse(String csv) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < csv.length(); i++) {
            char c = csv.charAt(i);
            if (quoted) {
                if (c != '"') {
                    field.append(c);
                } else if (i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                    field.append(c);
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"' && field.isEmpty()) {
                quoted = true;
            } else if (c == ';' || c == '\n') {
                row.add(field.toString());
                field.setLength(0);
                if (c == '\n') {
                    rows.add(row);
                    row = new ArrayList<>();
                }
            } else if (c != '\r') {
                field.append(c);
            }
        }
        if (!field.isEmpty() || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    private static boolean isHospitalOnly(String category) {
        String normalized = key(category);
        return normalized.startsWith("RADIOF") || normalized.startsWith("GASES");
    }

    private static boolean isBroken(String text) {
        return text.indexOf('?') >= 0 || text.indexOf('\uFFFD') >= 0;
    }

    private static String clean(String text) {
        String decoded = HTML_CODE.matcher(text).replaceAll(match ->
                Matcher.quoteReplacement(Character.toString(Integer.parseInt(match.group(1)))));
        return decoded.replace(';', ',').replaceAll("\\s*\\+\\s*", " + ").replaceAll("\\s+,", ",").replaceAll("[\\s\\u00A0]+", " ").strip();
    }

    private static String key(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
    }

    /** Entre grafias do mesmo nome, a mais acentuada (a base perde acentos em parte dos registros); no empate, a mais comum. */
    private static String bestSpelling(Map<String, Integer> names) {
        return names.entrySet().stream()
                .max(Comparator.<Map.Entry<String, Integer>>comparingLong(name -> accents(name.getKey()))
                        .thenComparing(Map.Entry.comparingByValue())
                        .thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .orElse("");
    }

    private static long accents(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).codePoints()
                .filter(c -> Character.getType(c) == Character.NON_SPACING_MARK)
                .count();
    }

    private static String mostCommon(Map<String, Integer> values) {
        return values.entrySet().stream()
                .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey)
                .orElse("");
    }

    private static String activeIngredient(Entry entry) {
        String value = mostCommon(entry.activeIngredients);
        return value.length() <= TEXT_MAX ? value : "";
    }

    /** "LOSARTANA POTÁSSICA" → "Losartana Potássica"; palavras de até 3 letras ou com número ficam em maiúsculas (XR, AAS, T4). */
    private static String displayName(String name) {
        return WORD.matcher(name).replaceAll(match -> {
            String word = match.group();
            String lower = word.toLowerCase(Locale.ROOT);
            boolean middle = match.start() > 0 && match.end() < name.length();
            if (middle && CONNECTORS.contains(lower)) {
                return lower;
            }
            if (word.length() <= 3 || word.chars().anyMatch(Character::isDigit)) {
                return word.toUpperCase(Locale.ROOT);
            }
            return lower.substring(0, 1).toUpperCase(Locale.ROOT) + lower.substring(1);
        });
    }
}
