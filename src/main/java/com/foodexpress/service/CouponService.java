package com.foodexpress.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.foodexpress.dto.CouponApplication;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Coupon;
import com.foodexpress.model.enums.CouponType;
import com.foodexpress.repository.CouponRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.validation.Validators;

/**
 * The single authority on what a coupon is worth.
 *
 * <p>The discount is recomputed here every time it is needed, including at checkout, so a
 * figure shown on a screen can never become the figure that is charged.</p>
 */
public class CouponService {

    private final CouponRepository coupons;
    private final IdGenerator ids;

    public CouponService(CouponRepository coupons, IdGenerator ids) {
        this.coupons = coupons;
        this.ids = ids;
    }

    /**
     * Works out what a coupon code is worth against a subtotal.
     *
     * <p>A code that does not apply comes back as a rejected {@link CouponApplication} with a
     * message, because failing to qualify is a normal outcome rather than an error.</p>
     */
    public CouponApplication apply(String code, BigDecimal subtotal) {
        if (code == null || code.isBlank()) {
            return CouponApplication.none();
        }

        Optional<Coupon> found = coupons.findByCode(code);
        if (found.isEmpty()) {
            return CouponApplication.rejected(null,
                    "We could not find a coupon with the code " + code.trim().toUpperCase() + ".");
        }

        Coupon coupon = found.get();
        if (!coupon.isActive()) {
            return CouponApplication.rejected(coupon,
                    "The coupon " + coupon.getCode() + " is not active at the moment.");
        }
        if (coupon.isExpired()) {
            return CouponApplication.rejected(coupon,
                    "The coupon " + coupon.getCode() + " has expired.");
        }

        BigDecimal base = MoneyUtil.normalize(subtotal);
        if (!MoneyUtil.atLeast(base, coupon.getMinimumOrder())) {
            return CouponApplication.rejected(coupon,
                    "Spend " + MoneyUtil.format(coupon.getMinimumOrder()) + " or more to use "
                            + coupon.getCode() + ". Your items come to "
                            + MoneyUtil.format(base) + ".");
        }

        return switch (coupon.getType()) {
            case PERCENTAGE -> {
                BigDecimal raw = MoneyUtil.percentOf(base, coupon.getPercentage());
                BigDecimal capped = coupon.getMaxDiscount() == null
                        ? raw
                        : MoneyUtil.min(raw, coupon.getMaxDiscount());
                // Never discount more than the food itself costs.
                BigDecimal discount = MoneyUtil.min(capped, base);
                yield CouponApplication.discounting(coupon, discount,
                        coupon.getCode() + " applied: " + coupon.getPercentage() + "% off, saving "
                                + MoneyUtil.format(discount) + ".");
            }
            case FIXED_AMOUNT -> {
                BigDecimal discount = MoneyUtil.min(coupon.getAmount(), base);
                yield CouponApplication.discounting(coupon, discount,
                        coupon.getCode() + " applied: " + MoneyUtil.format(discount) + " off.");
            }
            case FREE_DELIVERY -> CouponApplication.freeingDelivery(coupon,
                    coupon.getCode() + " applied: your delivery fee is on us.");
        };
    }

    /**
     * Applies a coupon and fails loudly when it does not qualify.
     *
     * <p>Used at checkout, where a coupon that silently stopped applying between the cart
     * screen and order placement would change the price the customer agreed to.</p>
     */
    public CouponApplication requireApplicable(String code, BigDecimal subtotal) {
        CouponApplication application = apply(code, subtotal);
        if (code != null && !code.isBlank() && !application.accepted()) {
            throw new BusinessRuleException(application.message());
        }
        return application;
    }

    /** Records that a coupon was used on a placed order. */
    public void recordUsage(String code) {
        coupons.findByCode(code).ifPresent(coupon -> {
            coupon.recordUsage();
            coupons.save(coupon);
        });
    }

    /** Coupons a customer could currently use, for the "available coupons" list. */
    public List<Coupon> availableCoupons() {
        return coupons.findActive();
    }

    public List<Coupon> allCoupons() {
        return coupons.findAll();
    }

    public Coupon require(long couponId) {
        return coupons.findById(couponId).orElseThrow(
                () -> new NotFoundException("That coupon no longer exists."));
    }

    // =========================================================================
    // Admin management
    // =========================================================================

    /** Creates a coupon from the admin's coupon editor. */
    public Coupon create(String code, CouponType type, String description, int percentage,
                         BigDecimal amount, BigDecimal maxDiscount, BigDecimal minimumOrder) {
        String cleanCode = Validators.requireText(code, "Coupon code", 3, 20)
                .toUpperCase().replace(" ", "");

        if (coupons.findByCode(cleanCode).isPresent()) {
            throw new BusinessRuleException("A coupon with the code " + cleanCode
                    + " already exists.");
        }

        Coupon coupon = new Coupon(ids.next(Sequence.COUPON), cleanCode, type,
                Validators.requireText(description, "Description", 5, 120));
        applyRules(coupon, type, percentage, amount, maxDiscount, minimumOrder);
        return coupons.save(coupon);
    }

    /** Edits an existing coupon. */
    public Coupon update(long couponId, CouponType type, String description, int percentage,
                         BigDecimal amount, BigDecimal maxDiscount, BigDecimal minimumOrder) {
        Coupon coupon = require(couponId);
        coupon.setDescription(Validators.requireText(description, "Description", 5, 120));
        applyRules(coupon, type, percentage, amount, maxDiscount, minimumOrder);
        return coupons.save(coupon);
    }

    /**
     * Switches a coupon on or off.
     *
     * @return the coupon's active state after the call
     */
    public boolean toggleActive(long couponId) {
        Coupon coupon = require(couponId);
        coupon.setActive(!coupon.isActive());
        coupons.save(coupon);
        return coupon.isActive();
    }

    private static void applyRules(Coupon coupon, CouponType type, int percentage,
                                   BigDecimal amount, BigDecimal maxDiscount,
                                   BigDecimal minimumOrder) {
        coupon.setType(type);
        coupon.setMinimumOrder(
                Validators.requireNonNegativeAmount(MoneyUtil.normalize(minimumOrder),
                        "Minimum order"));

        switch (type) {
            case PERCENTAGE -> {
                if (percentage < 1 || percentage > 90) {
                    throw new BusinessRuleException(
                            "A percentage coupon must be between 1% and 90%.");
                }
                coupon.setPercentage(percentage);
                coupon.setAmount(MoneyUtil.ZERO);
                coupon.setMaxDiscount(maxDiscount == null ? null
                        : Validators.requirePositiveAmount(MoneyUtil.normalize(maxDiscount),
                        "Maximum discount"));
            }
            case FIXED_AMOUNT -> {
                coupon.setAmount(Validators.requirePositiveAmount(MoneyUtil.normalize(amount),
                        "Discount amount"));
                coupon.setPercentage(0);
                coupon.setMaxDiscount(null);
            }
            case FREE_DELIVERY -> {
                coupon.setPercentage(0);
                coupon.setAmount(MoneyUtil.ZERO);
                coupon.setMaxDiscount(null);
            }
        }
    }
}
