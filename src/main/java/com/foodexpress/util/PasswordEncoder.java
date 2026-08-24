package com.foodexpress.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * BCrypt password hashing.
 *
 * <p>Nothing is persisted in this demo, yet passwords are still hashed rather than stored in
 * plain text so the application demonstrates the correct pattern: the plain password never
 * leaves the sign-in screen, and only the hash is held on the {@code User}.</p>
 */
public final class PasswordEncoder {

    /**
     * BCrypt work factor. Ten is the library default; it is used here because the demo hashes
     * only a handful of distinct passwords at startup.
     */
    private static final int COST = 10;

    private PasswordEncoder() {
    }

    /** Hashes a plain password with a fresh random salt. */
    public static String hash(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(COST));
    }

    /**
     * Verifies a plain password against a stored hash.
     *
     * @return {@code false} for any null input or malformed hash rather than throwing
     */
    public static boolean matches(String plainPassword, String storedHash) {
        if (plainPassword == null || storedHash == null || storedHash.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, storedHash);
        } catch (IllegalArgumentException e) {
            // A stored value that is not a BCrypt hash can never match.
            return false;
        }
    }
}
