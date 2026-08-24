package com.foodexpress.dto;

/**
 * What the registration screen collects.
 *
 * <p>Carrying the fields as one value keeps the service signature stable and stops the
 * controller from having to know how an account is actually built.</p>
 */
public record RegistrationRequest(
        String fullName,
        String email,
        String phone,
        String password,
        String confirmPassword,
        String addressLine,
        String area,
        String city) {

    /** Registration without an initial address; the customer adds one later. */
    public static RegistrationRequest withoutAddress(String fullName, String email, String phone,
                                                     String password, String confirmPassword) {
        return new RegistrationRequest(fullName, email, phone, password, confirmPassword,
                null, null, null);
    }

    public boolean hasAddress() {
        return addressLine != null && !addressLine.isBlank()
                && area != null && !area.isBlank();
    }
}
