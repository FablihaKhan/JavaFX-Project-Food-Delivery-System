package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

import com.foodexpress.model.Coupon;

import javafx.collections.ObservableList;

/** Storage contract for discount codes. */
public interface CouponRepository extends CrudRepository<Coupon> {

    /** Case-insensitive lookup of a code typed at checkout. */
    Optional<Coupon> findByCode(String code);

    /** Coupons that are switched on and not past their date. */
    List<Coupon> findActive();

    /** Read-only observable view for the admin's coupon table. */
    ObservableList<Coupon> observableCoupons();
}
