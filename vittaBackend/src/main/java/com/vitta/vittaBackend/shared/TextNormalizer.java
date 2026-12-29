package com.vitta.vittaBackend.shared;

import java.text.Normalizer;
import java.util.Locale;

/** Normalização dos textos recebidos, feita no service antes de gravar ou comparar. */
public final class TextNormalizer {

    private TextNormalizer() {
    }

    /** Sem espaços nas pontas; {@code null} quando vier vazio ou só com espaços (campo opcional). */
    public static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Sem espaços nas pontas e em minúsculas, para cadastro e login compararem o mesmo valor. */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** Só letras e números, sem acentos, em minúsculas e separados por um espaço, para comparar textos de busca. */
    public static String normalizeSearch(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }
}
