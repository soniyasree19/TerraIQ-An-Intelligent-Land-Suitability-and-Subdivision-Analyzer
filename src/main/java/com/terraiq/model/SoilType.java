package com.terraiq.model;

import com.terraiq.exception.InvalidMapException;

public enum SoilType {
    LOAM, CLAY, SAND, BLACK, RED;

    public static SoilType parse(String text) {
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (RuntimeException e) {
            throw new InvalidMapException("Unknown soil type: '" + text + "' (use LOAM, CLAY, SAND, BLACK or RED)");
        }
    }

    public String pretty() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
