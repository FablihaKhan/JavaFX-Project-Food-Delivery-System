package com.foodexpress.dto;

import com.foodexpress.model.enums.PaymentMethod;

/**
 * What the checkout screen submits.
 *
 * <p>Deliberately carries no money at all. The customer chooses an address and a payment
 * method; every figure is recomputed by {@code CheckoutService} from the cart, so a total
 * shown on screen can never become the total that is charged.</p>
 *
 * @param customerId      who is ordering
 * @param addressId       which saved address to deliver to
 * @param paymentMethod   the simulated payment method
 * @param deliveryNote    an optional note for the rider
 * @param simulateFailure when true, the demo card payment is made to fail, so the failure
 *                        path can be shown during a demonstration
 */
public record PlaceOrderRequest(
        long customerId,
        long addressId,
        PaymentMethod paymentMethod,
        String deliveryNote,
        boolean simulateFailure) {

    public static PlaceOrderRequest of(long customerId, long addressId, PaymentMethod method,
                                       String deliveryNote) {
        return new PlaceOrderRequest(customerId, addressId, method, deliveryNote, false);
    }
}
