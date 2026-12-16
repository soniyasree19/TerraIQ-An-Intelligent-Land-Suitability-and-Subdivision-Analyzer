package com.terraiq.price;

import com.terraiq.usage.Finding;

import java.util.List;

/** Overall land risk. A sealed type, so every level must be handled explicitly. */
public sealed interface RiskResult permits RiskResult.Low, RiskResult.Medium, RiskResult.High {

    int score();

    List<Finding> findings();

    default String level() {
        if (this instanceof High) {
            return "HIGH";
        }
        return this instanceof Medium ? "MEDIUM" : "LOW";
    }

    record Low(int score, List<Finding> findings) implements RiskResult {
    }

    record Medium(int score, List<Finding> findings) implements RiskResult {
    }

    record High(int score, List<Finding> findings) implements RiskResult {
    }
}
