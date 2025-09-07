package com.example.fix.error;

/**
 * Exception thrown when retry attempts are exhausted.
 */
public class RetryExhaustedException extends Exception {
    
    public RetryExhaustedException(String message) {
        super(message);
    }
    
    public RetryExhaustedException(String message, Throwable cause) {
        super(message, cause);
    }
}