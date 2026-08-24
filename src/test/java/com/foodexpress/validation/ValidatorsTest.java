package com.foodexpress.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.exception.ValidationException;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Validators - shared field rules")
class ValidatorsTest {

    @Nested
    @DisplayName("email")
    class Email {

        @Test
        @DisplayName("accepts and lower-cases a valid address")
        void acceptsValid() {
            assertEquals("customer@foodexpress.com",
                    Validators.requireEmail("  Customer@FoodExpress.com "));
        }

        @Test
        @DisplayName("rejects a blank or malformed address")
        void rejectsInvalid() {
            assertThrows(ValidationException.class, () -> Validators.requireEmail(""));
            assertThrows(ValidationException.class, () -> Validators.requireEmail(null));
            assertThrows(ValidationException.class, () -> Validators.requireEmail("not-an-email"));
            assertThrows(ValidationException.class, () -> Validators.requireEmail("missing@domain"));
        }

        @Test
        @DisplayName("isValidEmail never throws")
        void predicate() {
            assertTrue(Validators.isValidEmail("a.b+c@example.co.uk"));
            assertFalse(Validators.isValidEmail(null));
            assertFalse(Validators.isValidEmail("nope"));
        }
    }

    @Nested
    @DisplayName("password")
    class Password {

        @Test
        @DisplayName("accepts the demo passwords")
        void acceptsDemoPasswords() {
            assertDoesNotThrow(() -> Validators.requirePassword("customer123"));
            assertDoesNotThrow(() -> Validators.requirePassword("admin123"));
        }

        @Test
        @DisplayName("rejects an empty or too short password")
        void rejectsShort() {
            assertThrows(ValidationException.class, () -> Validators.requirePassword(""));
            assertThrows(ValidationException.class, () -> Validators.requirePassword(null));
            assertThrows(ValidationException.class, () -> Validators.requirePassword("12345"));
        }

        @Test
        @DisplayName("confirmation must match")
        void confirmation() {
            assertDoesNotThrow(() -> Validators.requireMatchingPasswords("secret1", "secret1"));
            assertThrows(ValidationException.class,
                    () -> Validators.requireMatchingPasswords("secret1", "secret2"));
        }
    }

    @Nested
    @DisplayName("phone")
    class Phone {

        @Test
        @DisplayName("accepts Bangladeshi mobile formats")
        void acceptsValid() {
            assertEquals("01712345678", Validators.requirePhone("01712345678"));
            assertEquals("01712345678", Validators.requirePhone("017-1234 5678"));
            assertEquals("+8801912345678", Validators.requirePhone("+8801912345678"));
        }

        @Test
        @DisplayName("rejects a malformed number")
        void rejectsInvalid() {
            assertThrows(ValidationException.class, () -> Validators.requirePhone("12345"));
            assertThrows(ValidationException.class, () -> Validators.requirePhone("01212345678"));
        }
    }

    @Test
    @DisplayName("quantity must be between 1 and 99")
    void quantityBounds() {
        assertEquals(1, Validators.requireQuantity(1));
        assertEquals(99, Validators.requireQuantity(99));
        assertThrows(ValidationException.class, () -> Validators.requireQuantity(0));
        assertThrows(ValidationException.class, () -> Validators.requireQuantity(-3));
        assertThrows(ValidationException.class, () -> Validators.requireQuantity(100));
    }

    @Test
    @DisplayName("rating must be between 1 and 5 stars")
    void ratingBounds() {
        assertEquals(5, Validators.requireRating(5));
        assertThrows(ValidationException.class, () -> Validators.requireRating(0));
        assertThrows(ValidationException.class, () -> Validators.requireRating(6));
    }

    @Test
    @DisplayName("amount rules distinguish positive from non-negative")
    void amounts() {
        assertEquals(MoneyUtil.of("10.00"),
                Validators.requirePositiveAmount(MoneyUtil.of("10.00"), "Price"));
        assertThrows(ValidationException.class,
                () -> Validators.requirePositiveAmount(MoneyUtil.ZERO, "Price"));
        assertEquals(MoneyUtil.ZERO,
                Validators.requireNonNegativeAmount(MoneyUtil.ZERO, "Delivery fee"));
        assertThrows(ValidationException.class,
                () -> Validators.requireNonNegativeAmount(MoneyUtil.of("-1.00"), "Delivery fee"));
    }

    @Test
    @DisplayName("text rules trim and enforce length bounds")
    void textRules() {
        assertEquals("Kacchi Biryani", Validators.requireText("  Kacchi Biryani  ", "Item name"));
        assertThrows(ValidationException.class, () -> Validators.requireText("   ", "Item name"));
        assertThrows(ValidationException.class,
                () -> Validators.requireText("ab", "Item name", 3, 40));
        assertThrows(ValidationException.class,
                () -> Validators.requireText("x".repeat(41), "Item name", 3, 40));
    }

    @Test
    @DisplayName("requirePresent guards unselected choices")
    void presence() {
        assertEquals("CASH", Validators.requirePresent("CASH", "A payment method"));
        assertThrows(ValidationException.class,
                () -> Validators.requirePresent(null, "A delivery address"));
    }
}
