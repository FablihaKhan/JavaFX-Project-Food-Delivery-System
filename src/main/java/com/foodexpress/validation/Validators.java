package com.foodexpress.validation;

import java.math.BigDecimal;
import java.util.regex.Pattern;

import com.foodexpress.exception.ValidationException;

/**
 * Field-level validation rules shared by services and by the screens that collect input.
 *
 * <p>Each {@code require*} method either returns the cleaned value or throws a
 * {@link ValidationException} carrying a message that is safe to show to the user.</p>
 */
public final class Validators {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    /** Bangladeshi mobile numbers as used by the demo data, e.g. {@code 01712345678}. */
    private static final Pattern PHONE =
            Pattern.compile("^(?:\\+?880|0)1[3-9]\\d{8}$");

    public static final int MIN_PASSWORD_LENGTH = 6;

    private Validators() {
    }

    public static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        return value.trim();
    }

    public static String requireText(String value, String fieldName, int minLength, int maxLength) {
        String trimmed = requireText(value, fieldName);
        if (trimmed.length() < minLength) {
            throw new ValidationException(
                    fieldName + " must be at least " + minLength + " characters long.");
        }
        if (trimmed.length() > maxLength) {
            throw new ValidationException(
                    fieldName + " must be at most " + maxLength + " characters long.");
        }
        return trimmed;
    }

    public static String requireEmail(String value) {
        String trimmed = requireText(value, "Email address");
        String normalised = trimmed.toLowerCase();
        if (!EMAIL.matcher(normalised).matches()) {
            throw new ValidationException("Enter a valid email address, for example name@example.com.");
        }
        return normalised;
    }

    public static String requirePassword(String value) {
        if (value == null || value.isEmpty()) {
            throw new ValidationException("Password is required.");
        }
        if (value.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException(
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
        }
        return value;
    }

    public static void requireMatchingPasswords(String password, String confirmation) {
        if (!java.util.Objects.equals(password, confirmation)) {
            throw new ValidationException("The two passwords do not match.");
        }
    }

    public static String requirePhone(String value) {
        String trimmed = requireText(value, "Phone number").replace(" ", "").replace("-", "");
        if (!PHONE.matcher(trimmed).matches()) {
            throw new ValidationException(
                    "Enter a valid mobile number, for example 01712345678.");
        }
        return trimmed;
    }

    public static int requireQuantity(int quantity) {
        if (quantity < 1) {
            throw new ValidationException("Quantity must be at least 1.");
        }
        if (quantity > 99) {
            throw new ValidationException("Quantity cannot be more than 99 per item.");
        }
        return quantity;
    }

    public static BigDecimal requirePositiveAmount(BigDecimal amount, String fieldName) {
        if (amount == null) {
            throw new ValidationException(fieldName + " is required.");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException(fieldName + " must be greater than zero.");
        }
        return amount;
    }

    public static BigDecimal requireNonNegativeAmount(BigDecimal amount, String fieldName) {
        if (amount == null) {
            throw new ValidationException(fieldName + " is required.");
        }
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
        return amount;
    }

    public static int requireRating(int rating) {
        if (rating < 1 || rating > 5) {
            throw new ValidationException("Choose a rating between 1 and 5 stars.");
        }
        return rating;
    }

    public static <T> T requirePresent(T value, String what) {
        if (value == null) {
            throw new ValidationException(what + " must be selected.");
        }
        return value;
    }

    /** Returns {@code true} when the value looks like a well-formed email address. */
    public static boolean isValidEmail(String value) {
        return value != null && EMAIL.matcher(value.trim().toLowerCase()).matches();
    }
}
