package com.foodexpress.exception;

/**
 * Raised when an entity id is not present in a repository.
 */
public class NotFoundException extends AppException {

    public NotFoundException(String message) {
        super(message);
    }

    public NotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
