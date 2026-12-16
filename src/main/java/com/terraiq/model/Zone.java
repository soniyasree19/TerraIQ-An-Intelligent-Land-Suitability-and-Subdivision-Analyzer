package com.terraiq.model;

import com.terraiq.exception.InvalidMapException;

public enum Zone {
    AGRICULTURAL, RESIDENTIAL, COMMERCIAL, INDUSTRIAL;

    public static Zone parse(String text) {
        try {
            return valueOf(text.trim().toUpperCase());
        } catch (RuntimeException e) {
            throw new InvalidMapException("Unknown zone: '" + text
                    + "' (use AGRICULTURAL, RESIDENTIAL, COMMERCIAL or INDUSTRIAL)");
        }
    }

    public String pretty() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }
}
