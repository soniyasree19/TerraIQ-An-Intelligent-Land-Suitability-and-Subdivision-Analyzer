package com.terraiq;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Test helper: reads the INSERT statements of data.sql into plain rows, so the tests can use the same sample
 * data as the database without needing a SQL server. Only handles "INSERT IGNORE INTO t (cols) VALUES (...),(...);".
 */
final class SqlSeed {
    private static final Pattern INSERT = Pattern.compile(
            "INSERT IGNORE INTO (\\w+)\\s*\\(([^)]*)\\)\\s*VALUES\\s*(.*);", Pattern.DOTALL);

    private SqlSeed() {
    }

    /** table name -> rows (column name -> text value, null for SQL NULL). */
    static Map<String, List<Map<String, String>>> load() {
        try (InputStream in = SqlSeed.class.getResourceAsStream("/data.sql")) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Map<String, List<Map<String, String>>> parse(String script) {
        Map<String, List<Map<String, String>>> tables = new LinkedHashMap<>();
        StringBuilder stmt = new StringBuilder();
        for (String raw : script.split("\\R")) {
            String line = raw.trim();
            if (line.startsWith("--") || line.isEmpty()) {
                continue;
            }
            stmt.append(line).append('\n');
            if (line.endsWith(";")) {
                Matcher m = INSERT.matcher(stmt.toString().trim());
                if (!m.matches()) {
                    throw new IllegalStateException("Cannot read statement: " + stmt);
                }
                String table = m.group(1);
                String[] cols = m.group(2).split(",");
                for (int i = 0; i < cols.length; i++) {
                    cols[i] = cols[i].trim();
                }
                for (List<String> values : tuples(m.group(3))) {
                    if (values.size() != cols.length) {
                        throw new IllegalStateException("Wrong number of values in " + table + ": " + values);
                    }
                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 0; i < cols.length; i++) {
                        row.put(cols[i], values.get(i));
                    }
                    tables.computeIfAbsent(table, k -> new ArrayList<>()).add(row);
                }
                stmt.setLength(0);
            }
        }
        return tables;
    }

    /** Splits "(1, 'a'), (2, 'b');" into value lists. */
    private static List<List<String>> tuples(String text) {
        List<List<String>> out = new ArrayList<>();
        List<String> current = null;
        StringBuilder token = new StringBuilder();
        boolean quoted = false;
        boolean wasQuoted = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '\'' && i + 1 < text.length() && text.charAt(i + 1) == '\'') {
                    token.append('\'');
                    i++;
                } else if (ch == '\'') {
                    quoted = false;
                } else {
                    token.append(ch);
                }
                continue;
            }
            if (ch == '\'') {
                quoted = true;
                wasQuoted = true;
            } else if (ch == '(' && current == null) {
                current = new ArrayList<>();
                token.setLength(0);
                wasQuoted = false;
            } else if ((ch == ',' || ch == ')') && current != null) {
                String v = token.toString().trim();
                current.add(!wasQuoted && v.equalsIgnoreCase("NULL") ? null : v);
                token.setLength(0);
                wasQuoted = false;
                if (ch == ')') {
                    out.add(current);
                    current = null;
                }
            } else if (current != null) {
                token.append(ch);
            }
        }
        return out;
    }
}
