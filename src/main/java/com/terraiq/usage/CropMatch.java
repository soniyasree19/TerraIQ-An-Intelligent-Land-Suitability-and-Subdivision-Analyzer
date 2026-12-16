package com.terraiq.usage;

import java.util.List;

public record CropMatch(CropRequirement crop, int percent, Verdict verdict, List<Finding> findings) {

    public enum Verdict {
        SUITABLE, CONDITIONAL, UNSUITABLE
    }
}
