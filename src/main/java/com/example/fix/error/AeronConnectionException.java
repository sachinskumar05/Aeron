package com.example.fix.error;

/**
 * Exception thrown when Aeron connection issues occur.
 */
public class AeronConnectionException extends RuntimeException {
    
    public AeronConnectionException(String message) {
        super(message);
    }
    
    public AeronConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}