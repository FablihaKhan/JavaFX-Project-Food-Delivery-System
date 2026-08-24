package com.foodexpress.exception;

/**
 * Raised for unknown accounts, wrong passwords and blocked users.
 */
public class AuthException extends AppException {

    public AuthException(String message) {
        super(message);
    }

    public AuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
