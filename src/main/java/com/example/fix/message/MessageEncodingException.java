package com.example.fix.message;

/**
 * Exception thrown when message encoding fails.
 */
public class MessageEncodingException extends Exception {

    /**
     * Creates a MessageEncodingException with a message.
     *
     * @param message error message
     */
    public MessageEncodingException(String message) {
        super(message);
    }

    /**
     * Creates a MessageEncodingException with a message and cause.
     *
     * @param message error message
     * @param cause underlying cause
     */
    public MessageEncodingException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates a MessageEncodingException with a cause.
     *
     * @param cause underlying cause
     */
    public MessageEncodingException(Throwable cause) {
        super(cause);
    }
}