package com.foodexpress.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.RestaurantManager;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.repository.UserRepository;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.validation.Validators;

/**
 * Everything a customer's browsing screens need from the restaurant catalogue.
 *
 * <p>Filtering, searching and sorting all live here rather than in the controllers, so the home
 * screen only has to render whatever list it is handed.</p>
 */
public class RestaurantService {

    /** How a customer can order the restaurant list. */
    public enum SortOption {
        RECOMMENDED("Recommended"),
        RATING_HIGH_FIRST("Top rated"),
        DELIVERY_FEE_LOW_FIRST("Lowest delivery fee"),
        FASTEST_DELIVERY("Fastest delivery"),
        NAME_A_TO_Z("Name A to Z");

        private final String label;

        SortOption(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** The filter state of the browsing screen, as one value. */
    public record BrowseFilter(String query, String category, boolean openOnly,
                               boolean favouritesOnly, SortOption sort) {

        public static BrowseFilter defaults() {
            return new BrowseFilter("", null, false, false, SortOption.RECOMMENDED);
        }

        public BrowseFilter withQuery(String newQuery) {
            return new BrowseFilter(newQuery, category, openOnly, favouritesOnly, sort);
        }

        public BrowseFilter withCategory(String newCategory) {
            return new BrowseFilter(query, newCategory, openOnly, favouritesOnly, sort);
        }

        public BrowseFilter withOpenOnly(boolean newOpenOnly) {
            return new BrowseFilter(query, category, newOpenOnly, favouritesOnly, sort);
        }

        public BrowseFilter withFavouritesOnly(boolean newFavouritesOnly) {
            return new BrowseFilter(query, category, openOnly, newFavouritesOnly, sort);
        }

        public BrowseFilter withSort(SortOption newSort) {
            return new BrowseFilter(query, category, openOnly, favouritesOnly, newSort);
        }
    }

    /** Label of the "all cuisines" chip; not a real category. */
    public static final String ALL_CATEGORIES = "All";

    private final RestaurantRepository restaurants;
    private final UserRepository users;

    public RestaurantService(RestaurantRepository restaurants, UserRepository users) {
        this.restaurants = restaurants;
        this.users = users;
    }

    /**
     * The restaurants a customer should see, already filtered and sorted.
     *
     * <p>Only approved restaurants are ever returned: one awaiting admin approval is invisible
     * to customers no matter what the filter says.</p>
     */
    public List<Restaurant> browse(BrowseFilter filter, Customer customer) {
        List<Restaurant> result = restaurants.findApproved().stream()
                .filter(restaurant -> matchesQuery(restaurant, filter.query()))
                .filter(restaurant -> matchesCategory(restaurant, filter.category()))
                .filter(restaurant -> !filter.openOnly() || restaurant.isOpen())
                .filter(restaurant -> !filter.favouritesOnly()
                        || (customer != null && customer.isFavourite(restaurant.getId())))
                .sorted(comparatorFor(filter.sort()))
                .toList();
        return result;
    }

    /** Every cuisine category present in the approved catalogue, prefixed with "All". */
    public List<String> browsableCategories() {
        Set<String> categories = new LinkedHashSet<>();
        categories.add(ALL_CATEGORIES);
        restaurants.findApproved().stream()
                .map(Restaurant::getCuisineCategory)
                .filter(category -> category != null && !category.isBlank())
                .sorted()
                .forEach(categories::add);
        return List.copyOf(categories);
    }

    /** A restaurant by id, whatever its approval state. */
    public Restaurant require(long restaurantId) {
        return restaurants.findById(restaurantId).orElseThrow(
                () -> new NotFoundException("That restaurant is no longer available."));
    }

    /** The restaurant a manager account owns. */
    public Restaurant requireForManager(long managerId) {
        return restaurants.findByManagerId(managerId).orElseThrow(
                () -> new NotFoundException("No restaurant is assigned to this manager account."));
    }

    /** A customer's favourite restaurants, in the order they were added. */
    public List<Restaurant> favouritesOf(Customer customer) {
        return customer.getFavouritesInOrder().stream()
                .map(restaurants::findById)
                .flatMap(java.util.Optional::stream)
                .filter(Restaurant::isApproved)
                .toList();
    }

    /**
     * Adds or removes a favourite.
     *
     * @return {@code true} if the restaurant is a favourite after the call
     */
    public boolean toggleFavourite(Customer customer, long restaurantId) {
        require(restaurantId);
        boolean nowFavourite = customer.toggleFavourite(restaurantId);
        users.save(customer);
        return nowFavourite;
    }

    // =========================================================================
    // Manager operations
    // =========================================================================

    /**
     * Opens or closes a restaurant.
     *
     * @param manager the account making the change, checked against the restaurant's owner
     * @return the restaurant's open state after the call
     */
    public boolean setOpen(RestaurantManager manager, long restaurantId, boolean open) {
        Restaurant restaurant = requireOwnedBy(manager, restaurantId);
        restaurant.setOpen(open);
        restaurants.save(restaurant);
        return restaurant.isOpen();
    }

    /** Flips the open/closed switch. */
    public boolean toggleOpen(RestaurantManager manager, long restaurantId) {
        Restaurant restaurant = requireOwnedBy(manager, restaurantId);
        return setOpen(manager, restaurantId, !restaurant.isOpen());
    }

    /** Updates the parts of the profile a manager is allowed to change. */
    public Restaurant updateProfile(RestaurantManager manager, long restaurantId, String name,
                                    String description, String cuisineCategory, String area,
                                    String phone, BigDecimal deliveryFee,
                                    BigDecimal minimumOrder, int preparationMinutes,
                                    int deliveryMinutes) {
        Restaurant restaurant = requireOwnedBy(manager, restaurantId);

        restaurant.setName(Validators.requireText(name, "Restaurant name", 3, 60));
        restaurant.setDescription(description);
        restaurant.setCuisineCategory(
                Validators.requireText(cuisineCategory, "Cuisine category", 2, 40));
        restaurant.setArea(Validators.requireText(area, "Area", 2, 40));
        restaurant.setPhone(Validators.requirePhone(phone));
        restaurant.setDeliveryFee(
                Validators.requireNonNegativeAmount(MoneyUtil.normalize(deliveryFee),
                        "Delivery fee"));
        restaurant.setMinimumOrder(
                Validators.requireNonNegativeAmount(MoneyUtil.normalize(minimumOrder),
                        "Minimum order"));

        if (preparationMinutes < 1 || preparationMinutes > 180) {
            throw new BusinessRuleException("Preparation time must be between 1 and 180 minutes.");
        }
        if (deliveryMinutes < 1 || deliveryMinutes > 180) {
            throw new BusinessRuleException("Delivery time must be between 1 and 180 minutes.");
        }
        restaurant.setPreparationMinutes(preparationMinutes);
        restaurant.setDeliveryMinutes(deliveryMinutes);

        restaurants.save(restaurant);
        return restaurant;
    }

    /**
     * Fails unless the manager owns the restaurant.
     *
     * <p>Every manager-facing operation goes through here, so a screen cannot reach another
     * restaurant's data even by passing the wrong id.</p>
     */
    public Restaurant requireOwnedBy(RestaurantManager manager, long restaurantId) {
        Restaurant restaurant = require(restaurantId);
        if (!manager.manages(restaurantId)
                || restaurant.getManagerId() == null
                || restaurant.getManagerId() != manager.getId()) {
            throw new BusinessRuleException(
                    "This restaurant is managed by another account.");
        }
        return restaurant;
    }

    /** The most highly rated open restaurants, for the home screen's featured strip. */
    public List<Restaurant> topRated(int limit) {
        return restaurants.findApproved().stream()
                .filter(Restaurant::isOpen)
                .sorted(Comparator.comparingDouble(Restaurant::getRating).reversed())
                .limit(limit)
                .toList();
    }

    private static boolean matchesQuery(Restaurant restaurant, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String needle = query.trim().toLowerCase();
        return contains(restaurant.getName(), needle)
                || contains(restaurant.getCuisineCategory(), needle)
                || contains(restaurant.getArea(), needle)
                || contains(restaurant.getDescription(), needle);
    }

    private static boolean matchesCategory(Restaurant restaurant, String category) {
        return category == null || category.isBlank() || ALL_CATEGORIES.equals(category)
                || category.equalsIgnoreCase(restaurant.getCuisineCategory());
    }

    private static boolean contains(String value, String lowercaseNeedle) {
        return value != null && value.toLowerCase().contains(lowercaseNeedle);
    }

    /**
     * "Recommended" puts open restaurants first and orders them by rating, which is what a
     * customer actually wants to see at the top of the list.
     */
    private static Comparator<Restaurant> comparatorFor(SortOption sort) {
        Comparator<Restaurant> openFirst =
                Comparator.comparing(Restaurant::isOpen).reversed();
        return switch (sort == null ? SortOption.RECOMMENDED : sort) {
            case RECOMMENDED -> openFirst
                    .thenComparing(Comparator.comparingDouble(Restaurant::getRating).reversed())
                    .thenComparing(Restaurant::getName);
            case RATING_HIGH_FIRST ->
                    Comparator.comparingDouble(Restaurant::getRating).reversed()
                            .thenComparing(Restaurant::getName);
            case DELIVERY_FEE_LOW_FIRST ->
                    Comparator.comparing(Restaurant::getDeliveryFee)
                            .thenComparing(Restaurant::getName);
            case FASTEST_DELIVERY ->
                    Comparator.comparingInt(Restaurant::getEstimatedMinutes)
                            .thenComparing(Restaurant::getName);
            case NAME_A_TO_Z -> Comparator.comparing(Restaurant::getName);
        };
    }
}
