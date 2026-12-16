package com.terraiq.data;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads queries.sql. A line "-- Q3: Some title" starts query 3; the query ends at its semicolon.
 * Other comment lines are ignored.
 */
public final class QueryScript {
    private static final Pattern HEADER = Pattern.compile("^--\\s*Q(\\d+):\\s*(.+)$");

    public record Query(int number, String title, String sql) {
    }

    private QueryScript() {
    }

    public static List<Query> parse(String text) {
        List<Query> queries = new ArrayList<>();
        int number = 0;
        String title = null;
        StringBuilder sql = new StringBuilder();
        for (String raw : text.split("\\R")) {
            String line = raw.trim();
            Matcher m = HEADER.matcher(line);
            if (m.matches()) {
                number = Integer.parseInt(m.group(1));
                title = m.group(2).trim();
                sql.setLength(0);
                continue;
            }
            if (line.startsWith("--") || line.isEmpty() || title == null) {
                continue;
            }
            if (sql.length() > 0) {
                sql.append('\n');
            }
            sql.append(raw.stripTrailing());
            if (line.endsWith(";")) {
                String body = sql.toString().trim();
                queries.add(new Query(number, title, body.substring(0, body.length() - 1).trim()));
                title = null;
                sql.setLength(0);
            }
        }
        return queries;
    }
}
