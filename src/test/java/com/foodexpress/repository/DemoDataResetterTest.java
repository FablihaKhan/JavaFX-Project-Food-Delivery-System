package com.foodexpress.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.TestFixture;

import java.util.List;

import com.foodexpress.model.Restaurant;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;
import com.foodexpress.model.enums.UserStatus;
import com.foodexpress.util.IdGenerator.Sequence;

import javafx.collections.ObservableList;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DemoDataResetter - restoring the original dataset")
class DemoDataResetterTest {

    private TestFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
    }

    @Test
    @DisplayName("a reset restores exactly the same counts")
    void resetRestoresCounts() {
        long users = fixture.users.count();
        long restaurants = fixture.restaurants.count();
        long menuItems = fixture.menus.count();
        long orders = fixture.orders.count();
        long coupons = fixture.coupons.count();
        long reviews = fixture.reviews.count();
        int complaints = fixture.store.complaints().size();

        fixture.resetter.reset();

        assertEquals(users, fixture.users.count());
        assertEquals(restaurants, fixture.restaurants.count());
        assertEquals(menuItems, fixture.menus.count());
        assertEquals(orders, fixture.orders.count());
        assertEquals(coupons, fixture.coupons.count());
        assertEquals(reviews, fixture.reviews.count());
        assertEquals(complaints, fixture.store.complaints().size());
    }

    @Test
    @DisplayName("a reset discards everything created during the session")
    void resetDiscardsSessionChanges() {
        User extra = new User(fixture.ids.next(Sequence.USER), "Session Person",
                "session@foodexpress.com", "hash", "01711111113", Role.CUSTOMER);
        fixture.users.save(extra);
        assertTrue(fixture.users.existsByEmail("session@foodexpress.com"));

        fixture.resetter.reset();

        assertFalse(fixture.users.existsByEmail("session@foodexpress.com"),
                "an account created during the session must not survive a reset");
    }

    @Test
    @DisplayName("a reset undoes edits made to seeded entities")
    void resetUndoesEdits() {
        User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
        customer.setStatus(UserStatus.BLOCKED);
        customer.setFullName("Edited Name");
        fixture.users.save(customer);

        fixture.resetter.reset();

        User reloaded = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
        assertEquals(UserStatus.ACTIVE, reloaded.getStatus());
        assertEquals("Ayesha Rahman", reloaded.getFullName());
        assertNotSame(customer, reloaded, "a reset should rebuild the entities");
    }

    @Test
    @DisplayName("id sequences rewind, so a reset reproduces the original ids")
    void resetRewindsIdSequences() {
        List<Long> restaurantIdsBefore =
                fixture.restaurants.findAll().stream().map(Restaurant::getId).sorted().toList();
        List<String> orderNumbersBefore = fixture.orders.findAll().stream()
                .map(order -> order.getOrderNumber()).sorted().toList();

        fixture.resetter.reset();

        List<Long> restaurantIdsAfter =
                fixture.restaurants.findAll().stream().map(Restaurant::getId).sorted().toList();
        List<String> orderNumbersAfter = fixture.orders.findAll().stream()
                .map(order -> order.getOrderNumber()).sorted().toList();

        assertEquals(restaurantIdsBefore, restaurantIdsAfter);
        assertEquals(orderNumbersBefore, orderNumbersAfter);
    }

    @Test
    @DisplayName("the observable lists survive a reset, so bound screens keep working")
    void observableListInstancesSurvive() {
        ObservableList<User> boundBefore = fixture.users.observableUsers();
        ObservableList<Restaurant> restaurantsBefore = fixture.restaurants.observableRestaurants();
        int userCountBefore = boundBefore.size();

        fixture.resetter.reset();

        assertSame(boundBefore, fixture.users.observableUsers(),
                "the view handed to bound screens must be the same instance after a reset");
        assertSame(restaurantsBefore, fixture.restaurants.observableRestaurants());
        assertEquals(userCountBefore, boundBefore.size(),
                "the same list instance should have been refilled");
    }

    @Test
    @DisplayName("resetting twice in a row does not duplicate the data")
    void repeatedResetsAreIdempotent() {
        long users = fixture.users.count();
        long orders = fixture.orders.count();

        fixture.resetter.reset();
        fixture.resetter.reset();
        fixture.resetter.reset();

        assertEquals(users, fixture.users.count());
        assertEquals(orders, fixture.orders.count());
    }

    @Test
    @DisplayName("the demo sign-ins still work after a reset")
    void demoAccountsSurviveAReset() {
        fixture.resetter.reset();

        for (String email : List.of("customer@foodexpress.com", "manager@foodexpress.com",
                "rider@foodexpress.com", "admin@foodexpress.com")) {
            assertTrue(fixture.users.existsByEmail(email), email + " should exist after a reset");
        }
    }
}
