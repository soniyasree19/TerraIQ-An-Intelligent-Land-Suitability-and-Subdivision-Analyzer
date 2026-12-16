package com.terraiq.usage;

import java.util.List;
import java.util.stream.Collectors;

/** A land-use score from 0 to 100 with the full explanation. */
public record Score(String use, int total, List<Finding> findings) {

    public String inline() {
        return findings.stream().map(Finding::format).collect(Collectors.joining(", "));
    }
}
