package com.example.fix.transport;

/**
 * Exception thrown by transport layer components when communication errors occur.
 */
public class TransportException extends Exception {

    /**
     * Creates a TransportException with a message.
     *
     * @param message error message
     */
    public TransportException(String message) {
        super(message);
    }

    /**
     * Creates a TransportException with a message and cause.
     *
     * @param message error message
     * @param cause underlying cause
     */
    public TransportException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates a TransportException with a cause.
     *
     * @param cause underlying cause
     */
    public TransportException(Throwable cause) {
        super(cause);
    }
}