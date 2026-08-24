package com.foodexpress.exception;

/**
 * Raised when user supplied input fails a validation rule.
 */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
