package com.foodexpress.model;

import java.util.Objects;

/**
 * A saved delivery address.
 *
 * <p>Coordinates are deliberately absent: the demo uses no GPS and no map service. The
 * {@code area} field is what the delivery-time estimate is based on.</p>
 */
public class Address {

    private final long id;
    private final long customerId;
    private String label;
    private String recipientName;
    private String phone;
    private String addressLine;
    private String area;
    private String city;
    private String deliveryNote;
    private boolean defaultAddress;

    public Address(long id, long customerId, String label, String recipientName, String phone,
                   String addressLine, String area, String city) {
        this.id = id;
        this.customerId = customerId;
        this.label = label;
        this.recipientName = recipientName;
        this.phone = phone;
        this.addressLine = addressLine;
        this.area = area;
        this.city = city;
        this.deliveryNote = "";
        this.defaultAddress = false;
    }

    public long getId() {
        return id;
    }

    public long getCustomerId() {
        return customerId;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public void setAddressLine(String addressLine) {
        this.addressLine = addressLine;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getDeliveryNote() {
        return deliveryNote;
    }

    public void setDeliveryNote(String deliveryNote) {
        this.deliveryNote = deliveryNote == null ? "" : deliveryNote;
    }

    public boolean isDefaultAddress() {
        return defaultAddress;
    }

    public void setDefaultAddress(boolean defaultAddress) {
        this.defaultAddress = defaultAddress;
    }

    /** One-line rendering used on the checkout and tracking screens. */
    public String getFullAddress() {
        return addressLine + ", " + area + ", " + city;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Address address && address.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return label + " - " + getFullAddress();
    }
}
