package com.foodexpress.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.foodexpress.model.enums.Role;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * A customer account with its addresses and favourite restaurants.
 *
 * <p>Addresses are held in an {@link ObservableList} so the address picker and the addresses
 * screen update themselves when one is added or removed.</p>
 */
public class Customer extends User {

    private final ObservableList<Address> addresses = FXCollections.observableArrayList();
    private final Set<Long> favouriteRestaurantIds = new LinkedHashSet<>();
    private Long defaultAddressId;

    public Customer(long id, String fullName, String email, String passwordHash, String phone) {
        super(id, fullName, email, passwordHash, phone, Role.CUSTOMER);
    }

    /** Live list, bound directly by the address screens. */
    public ObservableList<Address> getAddresses() {
        return addresses;
    }

    public void addAddress(Address address) {
        addresses.add(address);
        if (defaultAddressId == null || address.isDefaultAddress()) {
            setDefaultAddress(address.getId());
        }
    }

    public boolean removeAddress(long addressId) {
        boolean removed = addresses.removeIf(address -> address.getId() == addressId);
        if (removed && defaultAddressId != null && defaultAddressId == addressId) {
            defaultAddressId = addresses.isEmpty() ? null : addresses.get(0).getId();
            addresses.forEach(a -> a.setDefaultAddress(
                    defaultAddressId != null && a.getId() == defaultAddressId));
        }
        return removed;
    }

    public Optional<Address> findAddress(long addressId) {
        return addresses.stream().filter(a -> a.getId() == addressId).findFirst();
    }

    public Long getDefaultAddressId() {
        return defaultAddressId;
    }

    /** Marks one address as the default and clears the flag on all the others. */
    public void setDefaultAddress(long addressId) {
        this.defaultAddressId = addressId;
        addresses.forEach(a -> a.setDefaultAddress(a.getId() == addressId));
    }

    public Optional<Address> getDefaultAddress() {
        if (defaultAddressId == null) {
            return addresses.isEmpty() ? Optional.empty() : Optional.of(addresses.get(0));
        }
        return findAddress(defaultAddressId);
    }

    /** Read-only view; callers change favourites through the dedicated methods. */
    public Set<Long> getFavouriteRestaurantIds() {
        return Collections.unmodifiableSet(favouriteRestaurantIds);
    }

    public boolean isFavourite(long restaurantId) {
        return favouriteRestaurantIds.contains(restaurantId);
    }

    /**
     * Adds or removes a favourite.
     *
     * @return {@code true} if the restaurant is a favourite after the call
     */
    public boolean toggleFavourite(long restaurantId) {
        if (favouriteRestaurantIds.contains(restaurantId)) {
            favouriteRestaurantIds.remove(restaurantId);
            return false;
        }
        favouriteRestaurantIds.add(restaurantId);
        return true;
    }

    public void addFavourite(long restaurantId) {
        favouriteRestaurantIds.add(restaurantId);
    }

    public List<Long> getFavouritesInOrder() {
        return new ArrayList<>(favouriteRestaurantIds);
    }
}
