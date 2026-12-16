package com.terraiq.exception;

/** Thrown when a land map file is malformed or inconsistent. */
public class InvalidMapException extends RuntimeException {
    public InvalidMapException(String message) {
        super(message);
    }
}
