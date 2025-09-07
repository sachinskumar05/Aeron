package com.example.fix.order;

/**
 * Exception thrown by order processing components.
 */
public class OrderException extends Exception {

    /**
     * Creates an OrderException with a message.
     *
     * @param message error message
     */
    public OrderException(String message) {
        super(message);
    }

    /**
     * Creates an OrderException with a message and cause.
     *
     * @param message error message
     * @param cause underlying cause
     */
    public OrderException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates an OrderException with a cause.
     *
     * @param cause underlying cause
     */
    public OrderException(Throwable cause) {
        super(cause);
    }
}