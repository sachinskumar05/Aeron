package com.example.fix.message;

/**
 * Exception thrown when message decoding fails.
 */
public class MessageDecodingException extends Exception {

    /**
     * Creates a MessageDecodingException with a message.
     *
     * @param message error message
     */
    public MessageDecodingException(String message) {
        super(message);
    }

    /**
     * Creates a MessageDecodingException with a message and cause.
     *
     * @param message error message
     * @param cause underlying cause
     */
    public MessageDecodingException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates a MessageDecodingException with a cause.
     *
     * @param cause underlying cause
     */
    public MessageDecodingException(Throwable cause) {
        super(cause);
    }
}