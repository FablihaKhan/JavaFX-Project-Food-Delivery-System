package com.foodexpress.util;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Produces the unique identifiers used by the in-memory demo data.
 *
 * <p>One {@link AtomicLong} sequence per entity type keeps ids readable during a demo
 * (restaurants are 1, 2, 3 rather than sharing a global counter with menu items). Resetting
 * the demo data resets every sequence, so a reset run looks exactly like a fresh start.</p>
 */
public class IdGenerator {

    /** The entity families that get their own id sequence. */
    public enum Sequence {
        USER, ADDRESS, RESTAURANT, MENU_CATEGORY, MENU_ITEM, ORDER, ORDER_ITEM,
        ORDER_STATUS_HISTORY, PAYMENT, ASSIGNMENT, COUPON, REVIEW, NOTIFICATION, COMPLAINT
    }

    private static final long FIRST_ID = 1L;

    private final Map<Sequence, AtomicLong> sequences = new EnumMap<>(Sequence.class);

    /** Order numbers are sequential within a run: FE-2001, FE-2002, ... */
    private final AtomicLong orderNumberSequence = new AtomicLong(2001L);

    public IdGenerator() {
        reset();
    }

    /** Next id in the given sequence. */
    public long next(Sequence sequence) {
        return sequences.get(sequence).getAndIncrement();
    }

    /** Human-facing order number shown on every order screen. */
    public String nextOrderNumber() {
        return "FE-" + orderNumberSequence.getAndIncrement();
    }

    /** Demo transaction reference for a simulated payment. */
    public String nextTransactionReference() {
        return "TXN-DEMO-" + (100000 + sequences.get(Sequence.PAYMENT).get());
    }

    /**
     * Rewinds every sequence to its starting value.
     *
     * <p>Called by {@code DemoDataResetter} so a reset produces the same ids as a fresh
     * application start.</p>
     */
    public final void reset() {
        for (Sequence sequence : Sequence.values()) {
            sequences.put(sequence, new AtomicLong(FIRST_ID));
        }
        orderNumberSequence.set(2001L);
    }

    /** Current value of a sequence without consuming it; used by tests. */
    public long peek(Sequence sequence) {
        return sequences.get(sequence).get();
    }
}
