package com.toyota.diagnostico.application.support;

import java.util.Locale;

public final class Texts {

    private Texts() {
    }

    /** Los códigos se guardan en mayúsculas y sin espacios en los extremos. */
    public static String code(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Patrón LIKE "contiene", escapando % y _ (usar con el carácter de escape '\\'). */
    public static String likePattern(String query) {
        String escaped = query.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
