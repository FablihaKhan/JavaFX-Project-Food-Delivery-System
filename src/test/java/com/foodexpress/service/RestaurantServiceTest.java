package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.foodexpress.TestFixture;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.service.RestaurantService.BrowseFilter;
import com.foodexpress.service.RestaurantService.SortOption;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("RestaurantService - browsing, filtering and favourites")
class RestaurantServiceTest {

    private TestFixture fixture;
    private RestaurantService service;
    private Customer customer;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
        service = new RestaurantService(fixture.restaurants, fixture.users);
        customer = (Customer) fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
    }

    @Nested
    @DisplayName("what a customer may see")
    class Visibility {

        @Test
        @DisplayName("a restaurant awaiting approval is never shown to customers")
        void unapprovedRestaurantsAreHidden() {
            Restaurant pending = fixture.restaurants.findAll().stream()
                    .filter(r -> r.getApprovalStatus() == RestaurantApprovalStatus.PENDING)
                    .findFirst().orElseThrow();

            List<Restaurant> visible = service.browse(BrowseFilter.defaults(), customer);

            assertFalse(visible.contains(pending),
                    "a pending restaurant must not appear in the customer's browse list");
        }

        @Test
        @DisplayName("searching cannot surface an unapproved restaurant either")
        void searchDoesNotBypassApproval() {
            Restaurant pending = fixture.restaurants.findAll().stream()
                    .filter(r -> r.getApprovalStatus() == RestaurantApprovalStatus.PENDING)
                    .findFirst().orElseThrow();

            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withQuery(pending.getName()), customer);

            assertTrue(results.isEmpty(), "search must respect approval status");
        }

        @Test
        @DisplayName("approving a restaurant makes it visible immediately")
        void approvalMakesItVisible() {
            Restaurant pending = fixture.restaurants.findAll().stream()
                    .filter(r -> r.getApprovalStatus() == RestaurantApprovalStatus.PENDING)
                    .findFirst().orElseThrow();

            pending.setApprovalStatus(RestaurantApprovalStatus.APPROVED);
            fixture.restaurants.save(pending);

            assertTrue(service.browse(BrowseFilter.defaults(), customer).contains(pending));
        }
    }

    @Nested
    @DisplayName("search and filters")
    class Filtering {

        @Test
        @DisplayName("search matches name, cuisine, area and description")
        void searchFields() {
            assertFalse(service.browse(BrowseFilter.defaults().withQuery("biryani"), customer)
                    .isEmpty());
            assertFalse(service.browse(BrowseFilter.defaults().withQuery("BANANI"), customer)
                    .isEmpty());
            assertFalse(service.browse(BrowseFilter.defaults().withQuery("stone-baked"), customer)
                    .isEmpty());
            assertTrue(service.browse(BrowseFilter.defaults().withQuery("zzz-nothing"), customer)
                    .isEmpty());
        }

        @Test
        @DisplayName("the category filter returns only that cuisine")
        void categoryFilter() {
            List<Restaurant> burgers =
                    service.browse(BrowseFilter.defaults().withCategory("Burgers"), customer);

            assertFalse(burgers.isEmpty());
            burgers.forEach(r -> assertEquals("Burgers", r.getCuisineCategory()));
        }

        @Test
        @DisplayName("the \"All\" category is not treated as a real cuisine")
        void allCategoryShowsEverything() {
            int all = service.browse(
                    BrowseFilter.defaults().withCategory(RestaurantService.ALL_CATEGORIES),
                    customer).size();
            int unfiltered = service.browse(BrowseFilter.defaults(), customer).size();
            assertEquals(unfiltered, all);
        }

        @Test
        @DisplayName("the open-only filter excludes closed restaurants")
        void openOnlyFilter() {
            List<Restaurant> open =
                    service.browse(BrowseFilter.defaults().withOpenOnly(true), customer);
            List<Restaurant> everything = service.browse(BrowseFilter.defaults(), customer);

            assertTrue(open.size() < everything.size(),
                    "the fixture should contain at least one closed restaurant");
            open.forEach(restaurant -> assertTrue(restaurant.isOpen()));
        }

        @Test
        @DisplayName("filters combine rather than override each other")
        void filtersCombine() {
            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withCategory("Burgers").withOpenOnly(true), customer);

            results.forEach(restaurant -> {
                assertEquals("Burgers", restaurant.getCuisineCategory());
                assertTrue(restaurant.isOpen());
            });
        }

        @Test
        @DisplayName("the category list starts with \"All\" and covers every visible cuisine")
        void categoryList() {
            List<String> categories = service.browsableCategories();

            assertEquals(RestaurantService.ALL_CATEGORIES, categories.get(0));
            assertTrue(categories.size() >= 5, "expected All plus at least four cuisines");
            assertEquals(categories.size(), categories.stream().distinct().count());
        }
    }

    @Nested
    @DisplayName("sorting")
    class Sorting {

        @Test
        @DisplayName("top rated puts the highest rating first")
        void byRating() {
            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withSort(SortOption.RATING_HIGH_FIRST), customer);

            for (int i = 1; i < results.size(); i++) {
                assertTrue(results.get(i - 1).getRating() >= results.get(i).getRating(),
                        "results should be ordered by rating, highest first");
            }
        }

        @Test
        @DisplayName("lowest delivery fee puts the cheapest first")
        void byDeliveryFee() {
            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withSort(SortOption.DELIVERY_FEE_LOW_FIRST), customer);

            for (int i = 1; i < results.size(); i++) {
                assertTrue(results.get(i - 1).getDeliveryFee()
                                .compareTo(results.get(i).getDeliveryFee()) <= 0,
                        "results should be ordered by delivery fee, cheapest first");
            }
        }

        @Test
        @DisplayName("fastest delivery puts the shortest estimate first")
        void byEstimatedTime() {
            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withSort(SortOption.FASTEST_DELIVERY), customer);

            for (int i = 1; i < results.size(); i++) {
                assertTrue(results.get(i - 1).getEstimatedMinutes()
                                <= results.get(i).getEstimatedMinutes(),
                        "results should be ordered by estimated time, fastest first");
            }
        }

        @Test
        @DisplayName("recommended puts open restaurants ahead of closed ones")
        void recommendedPrefersOpen() {
            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withSort(SortOption.RECOMMENDED), customer);

            boolean seenClosed = false;
            for (Restaurant restaurant : results) {
                if (!restaurant.isOpen()) {
                    seenClosed = true;
                } else {
                    assertFalse(seenClosed, "an open restaurant appeared after a closed one");
                }
            }
        }

        @Test
        @DisplayName("name sorting is alphabetical")
        void byName() {
            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withSort(SortOption.NAME_A_TO_Z), customer);

            for (int i = 1; i < results.size(); i++) {
                assertTrue(results.get(i - 1).getName()
                                .compareTo(results.get(i).getName()) <= 0,
                        "results should be in alphabetical order");
            }
        }
    }

    @Nested
    @DisplayName("favourites")
    class Favourites {

        @Test
        @DisplayName("toggling adds then removes a favourite")
        void toggleAddsAndRemoves() {
            Restaurant restaurant = service.browse(BrowseFilter.defaults(), customer).get(0);

            assertTrue(service.toggleFavourite(customer, restaurant.getId()));
            assertTrue(customer.isFavourite(restaurant.getId()));

            assertFalse(service.toggleFavourite(customer, restaurant.getId()));
            assertFalse(customer.isFavourite(restaurant.getId()));
        }

        @Test
        @DisplayName("the favourites filter shows only saved restaurants")
        void favouritesFilter() {
            Restaurant restaurant = service.browse(BrowseFilter.defaults(), customer).get(0);
            service.toggleFavourite(customer, restaurant.getId());

            List<Restaurant> results = service.browse(
                    BrowseFilter.defaults().withFavouritesOnly(true), customer);

            assertEquals(1, results.size());
            assertEquals(restaurant, results.get(0));
        }

        @Test
        @DisplayName("favouritesOf keeps the order they were added in")
        void favouritesKeepOrder() {
            List<Restaurant> all = service.browse(BrowseFilter.defaults(), customer);
            service.toggleFavourite(customer, all.get(1).getId());
            service.toggleFavourite(customer, all.get(0).getId());

            List<Restaurant> favourites = service.favouritesOf(customer);

            assertEquals(List.of(all.get(1), all.get(0)), favourites);
        }

        @Test
        @DisplayName("favouriting an unknown restaurant is rejected")
        void unknownRestaurant() {
            assertThrows(NotFoundException.class,
                    () -> service.toggleFavourite(customer, 999_999L));
        }

        @Test
        @DisplayName("favourites are per customer, not shared")
        void favouritesArePerCustomer() {
            Customer other = (Customer) fixture.users.findByRole(Role.CUSTOMER).stream()
                    .filter(user -> user.getId() != customer.getId())
                    .findFirst().orElseThrow();

            Restaurant restaurant = service.browse(BrowseFilter.defaults(), customer).get(0);
            service.toggleFavourite(customer, restaurant.getId());

            assertTrue(customer.isFavourite(restaurant.getId()));
            assertFalse(other.isFavourite(restaurant.getId()));
        }
    }

    @Nested
    @DisplayName("lookups")
    class Lookups {

        @Test
        @DisplayName("an unknown restaurant id is reported clearly")
        void unknownId() {
            assertThrows(NotFoundException.class, () -> service.require(999_999L));
        }

        @Test
        @DisplayName("a manager resolves to exactly their own restaurant")
        void managerLookup() {
            var manager = fixture.users.findByEmail("manager@foodexpress.com").orElseThrow();
            Restaurant owned = service.requireForManager(manager.getId());

            assertEquals(manager.getId(), owned.getManagerId());
        }

        @Test
        @DisplayName("an account with no restaurant is reported rather than returning null")
        void managerWithoutRestaurant() {
            assertThrows(NotFoundException.class,
                    () -> service.requireForManager(customer.getId()));
        }

        @Test
        @DisplayName("topRated returns open restaurants ordered by rating")
        void topRated() {
            List<Restaurant> top = service.topRated(3);

            assertTrue(top.size() <= 3);
            top.forEach(restaurant -> assertTrue(restaurant.isOpen()));
            for (int i = 1; i < top.size(); i++) {
                assertTrue(top.get(i - 1).getRating() >= top.get(i).getRating());
            }
        }
    }
}
