package com.terraiq.data;

import java.util.List;

/** The answer of one SQL analysis query, ready to print as a table. */
public record QueryResult(String title, String sql, List<String> columns, List<List<String>> rows) {
}
