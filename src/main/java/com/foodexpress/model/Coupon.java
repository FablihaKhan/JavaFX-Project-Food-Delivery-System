package com.foodexpress.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.CouponType;
import com.foodexpress.util.MoneyUtil;

/**
 * A demo discount code.
 *
 * <p>The coupon carries its own rules; whether they are met for a given cart is decided by
 * {@code CouponService}, which is the only place the discount is ever computed.</p>
 */
public class Coupon {

    private final long id;
    private String code;
    private String description;
    private CouponType type;

    /** Percentage value for {@link CouponType#PERCENTAGE}, otherwise ignored. */
    private int percentage;

    /** Flat amount for {@link CouponType#FIXED_AMOUNT}, otherwise ignored. */
    private BigDecimal amount;

    /** Upper bound on the discount for a percentage coupon; {@code null} means uncapped. */
    private BigDecimal maxDiscount;

    /** Smallest subtotal the coupon applies to. */
    private BigDecimal minimumOrder;

    private boolean active;
    private LocalDateTime validUntil;
    private int usageCount;

    public Coupon(long id, String code, CouponType type, String description) {
        this.id = id;
        this.code = code == null ? null : code.toUpperCase();
        this.type = type;
        this.description = description;
        this.percentage = 0;
        this.amount = MoneyUtil.ZERO;
        this.maxDiscount = null;
        this.minimumOrder = MoneyUtil.ZERO;
        this.active = true;
        this.validUntil = LocalDateTime.now().plusMonths(6);
        this.usageCount = 0;
    }

    public long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code == null ? null : code.toUpperCase();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public CouponType getType() {
        return type;
    }

    public void setType(CouponType type) {
        this.type = type;
    }

    public int getPercentage() {
        return percentage;
    }

    public void setPercentage(int percentage) {
        this.percentage = percentage;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = MoneyUtil.normalize(amount);
    }

    public BigDecimal getMaxDiscount() {
        return maxDiscount;
    }

    public void setMaxDiscount(BigDecimal maxDiscount) {
        this.maxDiscount = maxDiscount == null ? null : MoneyUtil.normalize(maxDiscount);
    }

    public BigDecimal getMinimumOrder() {
        return minimumOrder;
    }

    public void setMinimumOrder(BigDecimal minimumOrder) {
        this.minimumOrder = MoneyUtil.normalize(minimumOrder);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getValidUntil() {
        return validUntil;
    }

    public void setValidUntil(LocalDateTime validUntil) {
        this.validUntil = validUntil;
    }

    public boolean isExpired() {
        return validUntil != null && validUntil.isBefore(LocalDateTime.now());
    }

    /** Usable in principle: switched on by the admin and not past its date. */
    public boolean isUsable() {
        return active && !isExpired();
    }

    public int getUsageCount() {
        return usageCount;
    }

    public void setUsageCount(int usageCount) {
        this.usageCount = usageCount;
    }

    public void recordUsage() {
        this.usageCount++;
    }

    /** Short human-readable summary of the benefit, shown on the coupon chip. */
    public String getBenefitLabel() {
        return switch (type) {
            case PERCENTAGE -> percentage + "% off"
                    + (maxDiscount == null ? "" : " up to " + MoneyUtil.format(maxDiscount));
            case FIXED_AMOUNT -> MoneyUtil.format(amount) + " off";
            case FREE_DELIVERY -> "Free delivery";
        };
    }

    /** Condition text, shown under the benefit. */
    public String getConditionLabel() {
        return MoneyUtil.isPositive(minimumOrder)
                ? "Minimum order " + MoneyUtil.format(minimumOrder)
                : "No minimum order";
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Coupon coupon && coupon.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return code + " - " + getBenefitLabel();
    }
}
