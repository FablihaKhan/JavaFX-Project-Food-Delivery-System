package com.foodexpress.model.enums;

/**
 * Simulated payment methods. No real payment gateway is contacted and no card details are
 * ever requested or stored.
 */
public enum PaymentMethod {

    CASH_ON_DELIVERY("Cash on delivery", "Pay the rider when the food arrives"),
    CARD_SIMULATION("Card (simulated)", "Demo card authorisation, no real card is used"),
    MOBILE_BANKING_SIMULATION("Mobile banking (simulated)", "Demo bKash / Nagad style payment");

    private final String label;
    private final String description;

    PaymentMethod(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /** Cash is collected on delivery; the other methods settle at checkout. */
    public boolean isPaidOnDelivery() {
        return this == CASH_ON_DELIVERY;
    }
}
