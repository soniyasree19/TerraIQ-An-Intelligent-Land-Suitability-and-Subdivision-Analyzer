package com.terraiq.usage;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Maximum points of each scoring rule. These are assumptions, not agronomy or zoning law.
 * Override any value with a property such as {@code score.farming.soil=25}.
 */
public final class ScoringConfig {
    private final Map<String, Integer> values = new HashMap<>();

    public ScoringConfig() {
    }

    public ScoringConfig(Properties props) {
        for (String key : props.stringPropertyNames()) {
            if (key.startsWith("score.")) {
                try {
                    values.put(key.substring("score.".length()), Integer.parseInt(props.getProperty(key).trim()));
                } catch (NumberFormatException ignored) {
                    // keep the default for this rule
                }
            }
        }
    }

    public int points(String key, int defaultValue) {
        return values.getOrDefault(key, defaultValue);
    }

    public static ScoringConfig defaults() {
        return new ScoringConfig();
    }
}
