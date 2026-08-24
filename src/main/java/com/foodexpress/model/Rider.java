package com.foodexpress.model;

import java.math.BigDecimal;

import com.foodexpress.model.enums.Role;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.util.MoneyUtil;

/**
 * A delivery rider.
 *
 * <p>A rider is assignable only when the account is {@link RiderApprovalStatus#APPROVED} and
 * the rider has gone online. Earnings accumulate as deliveries complete and are held as
 * {@link BigDecimal} like every other monetary value.</p>
 */
public class Rider extends User {

    private String vehicleType;
    private String vehicleNumber;
    private String zone;
    private boolean online;
    private RiderApprovalStatus approvalStatus;
    private BigDecimal totalEarnings;
    private int completedDeliveries;
    private double rating;
    private int ratingCount;

    public Rider(long id, String fullName, String email, String passwordHash, String phone,
                 String vehicleType, String vehicleNumber, String zone) {
        super(id, fullName, email, passwordHash, phone, Role.RIDER);
        this.vehicleType = vehicleType;
        this.vehicleNumber = vehicleNumber;
        this.zone = zone;
        this.online = false;
        this.approvalStatus = RiderApprovalStatus.APPROVED;
        this.totalEarnings = MoneyUtil.ZERO;
        this.completedDeliveries = 0;
        this.rating = 0.0;
        this.ratingCount = 0;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public void setVehicleNumber(String vehicleNumber) {
        this.vehicleNumber = vehicleNumber;
    }

    public String getZone() {
        return zone;
    }

    public void setZone(String zone) {
        this.zone = zone;
    }

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    public RiderApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(RiderApprovalStatus approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    /** A rider can receive an assignment only when approved, online and not blocked. */
    public boolean isAvailableForAssignment() {
        return online && approvalStatus.canDeliver() && !isBlocked();
    }

    public BigDecimal getTotalEarnings() {
        return totalEarnings;
    }

    public void addEarnings(BigDecimal amount) {
        this.totalEarnings = MoneyUtil.add(this.totalEarnings, amount);
    }

    public void setTotalEarnings(BigDecimal totalEarnings) {
        this.totalEarnings = MoneyUtil.normalize(totalEarnings);
    }

    public int getCompletedDeliveries() {
        return completedDeliveries;
    }

    public void setCompletedDeliveries(int completedDeliveries) {
        this.completedDeliveries = completedDeliveries;
    }

    public void incrementCompletedDeliveries() {
        this.completedDeliveries++;
    }

    public double getRating() {
        return rating;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public void setRating(double rating, int ratingCount) {
        this.rating = rating;
        this.ratingCount = ratingCount;
    }

    /** Folds a new star rating into the running average. */
    public void registerRating(int stars) {
        double total = rating * ratingCount + stars;
        ratingCount++;
        rating = Math.round((total / ratingCount) * 10.0) / 10.0;
    }

    public String getVehicleLabel() {
        return vehicleType + " - " + vehicleNumber;
    }

    /**
     * A friendly one-line label.
     *
     * <p>Overridden because a rider appears directly in the admin's assignment picker, where
     * the inherited "name &lt;email&gt; (ROLE)" form reads poorly.</p>
     */
    @Override
    public String toString() {
        return getFullName() + "  ·  " + getVehicleLabel() + "  ·  " + zone;
    }
}
