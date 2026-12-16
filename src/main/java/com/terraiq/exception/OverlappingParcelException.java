package com.terraiq.exception;

/** Thrown when a new survey claim overlaps an existing one. */
public class OverlappingParcelException extends RuntimeException {
    public OverlappingParcelException(String message) {
        super(message);
    }
}
