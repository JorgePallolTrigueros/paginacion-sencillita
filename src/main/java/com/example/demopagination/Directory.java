package com.example.demopagination;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Directory {

    static final int PAGE_SIZE = 8;
    static final int PAGE_LINKS = 5;
    static final List<String> DISCIPLINES =
            List.of("Identidad", "Editorial", "Ilustración", "Digital", "Espacios");

    private final JdbcClient jdbc;
    private final boolean demo;

    Directory(JdbcClient jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.demo = !environment.matchesProfiles("mysql");
    }

    record Result(List<Studio> studios, int page, int totalPages, long total, String query, String discipline) {
        long offset() { return (long) (page - 1) * PAGE_SIZE; }

        List<Integer> links() {
            int start = Math.max(1, Math.min(page - PAGE_LINKS / 2, totalPages - PAGE_LINKS + 1));
            return IntStream.rangeClosed(start, Math.min(totalPages, start + PAGE_LINKS - 1)).boxed().toList();
        }
    }

    boolean demo() { return demo; }

    List<String> disciplines() {
        return demo ? DISCIPLINES : List.of();
    }

    static String fold(String value) {
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }

    static int requestedPage(String raw) {
        try {
            return Math.max(1, Integer.parseInt(raw));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    @Transactional(readOnly = true)
    public Result find(String page, String text, String filter) {
        String q = text.strip();
        if (q.codePointCount(0, q.length()) > 100) q = q.substring(0, q.offsetByCodePoints(0, 100));
        String discipline = disciplines().contains(filter) ? filter : "";
        String pattern = "%" + fold(q).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";

        // Los nombres de columna son fijos y los valores siempre se enlazan como parámetros.
        String where = " WHERE 1=1";
        if (!discipline.isEmpty()) where += " AND disciplina = :discipline";
        if (!q.isEmpty()) {
            where += demo
                    ? " AND (search_name LIKE :q ESCAPE '!' OR search_description LIKE :q ESCAPE '!')"
                    : """
                       AND (CONVERT(name USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE :q ESCAPE '!'
                         OR CONVERT(description USING utf8mb4) COLLATE utf8mb4_unicode_ci LIKE :q ESCAPE '!')
                      """;
        }

        var parameters = Map.of("q", pattern, "discipline", discipline);
        long total = jdbc.sql("SELECT COUNT(*) FROM customer" + where)
                .params(parameters).query(Long.class).single();
        int last = (int) Math.min(Integer.MAX_VALUE, Math.ceilDiv(total, PAGE_SIZE));
        int current = Math.clamp(requestedPage(page), 1, Math.max(1, last));
        String fields = demo ? "disciplina" : "'Sin clasificar' AS disciplina";
        List<Studio> studios = total == 0 ? List.of() : jdbc.sql(
                "SELECT id, name, description, " + fields + " FROM customer" + where
                + " ORDER BY id LIMIT :size OFFSET :offset")
                .params(parameters).param("size", PAGE_SIZE).param("offset", (current - 1L) * PAGE_SIZE)
                .query(Studio.class).list();
        return new Result(studios, current, last, total, q, discipline);
    }
}
