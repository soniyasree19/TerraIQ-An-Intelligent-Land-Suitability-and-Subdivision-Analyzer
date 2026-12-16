package com.terraiq.usage;

/** One line of an explanation: which factor, how many points, and why. */
public record Finding(String factor, int points, String reason) {

    public String format() {
        return factor + " " + (points >= 0 ? "+" : "") + points + " (" + reason + ")";
    }
}
