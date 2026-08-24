package com.foodexpress.data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.foodexpress.model.Address;
import com.foodexpress.model.Complaint;
import com.foodexpress.model.Coupon;
import com.foodexpress.model.Customer;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Notification;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.OrderStatusHistory;
import com.foodexpress.model.Payment;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.RestaurantManager;
import com.foodexpress.model.Review;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.ComplaintStatus;
import com.foodexpress.model.enums.CouponType;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.model.enums.ReviewTarget;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.repository.CouponRepository;
import com.foodexpress.repository.MenuItemRepository;
import com.foodexpress.repository.NotificationRepository;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.repository.ReviewRepository;
import com.foodexpress.repository.RiderRepository;
import com.foodexpress.repository.UserRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.util.PasswordEncoder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Builds the entire demo dataset in memory when the application starts.
 *
 * <p>This is the only class that creates the initial data. It writes through the repository
 * interfaces rather than touching {@link DemoDataStore} directly, so the seeded data goes
 * through exactly the same path as data created by a user during the session.</p>
 *
 * <p>Nothing here reads a file, a database or a network resource. Running {@link #load()}
 * twice would duplicate the data, which is why {@code DemoDataResetter} always clears first.</p>
 */
public class DemoDataLoader {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    /** Shared password hashes so BCrypt runs four times instead of once per account. */
    private final String customerHash = PasswordEncoder.hash("customer123");
    private final String managerHash = PasswordEncoder.hash("manager123");
    private final String riderHash = PasswordEncoder.hash("rider123");
    private final String adminHash = PasswordEncoder.hash("admin123");

    private final IdGenerator ids;
    private final UserRepository users;
    private final RestaurantRepository restaurants;
    private final MenuItemRepository menus;
    private final OrderRepository orders;
    private final RiderRepository riders;
    private final CouponRepository coupons;
    private final ReviewRepository reviews;
    private final NotificationRepository notifications;
    private final DemoDataStore store;

    /**
     * Everything created during the current load, so later steps can reference earlier
     * entities. Replaced on every {@link #load()} so a reset never reuses stale objects.
     */
    private Seeded seeded = new Seeded();

    public DemoDataLoader(IdGenerator ids, UserRepository users, RestaurantRepository restaurants,
                          MenuItemRepository menus, OrderRepository orders, RiderRepository riders,
                          CouponRepository coupons, ReviewRepository reviews,
                          NotificationRepository notifications, DemoDataStore store) {
        this.ids = ids;
        this.users = users;
        this.restaurants = restaurants;
        this.menus = menus;
        this.orders = orders;
        this.riders = riders;
        this.coupons = coupons;
        this.reviews = reviews;
        this.notifications = notifications;
        this.store = store;
    }

    /** Loads the complete demo dataset. */
    public void load() {
        long start = System.currentTimeMillis();
        seeded = new Seeded();

        loadAdmin();
        loadCustomers();
        loadRestaurantsAndManagers();
        loadMenus();
        loadRiders();
        loadCoupons();
        loadOrders();
        loadComplaints();
        loadPromotionalNotifications();

        log.info("Demo data loaded in {} ms: {} users, {} restaurants, {} menu items, "
                        + "{} orders, {} riders, {} coupons, {} reviews, {} notifications, "
                        + "{} complaints",
                System.currentTimeMillis() - start,
                users.count(), restaurants.count(), menus.count(), orders.count(),
                riders.count(), coupons.count(), reviews.count(), notifications.count(),
                store.complaints().size());
    }

    // =========================================================================
    // Users
    // =========================================================================

    private void loadAdmin() {
        User admin = new User(ids.next(Sequence.USER), "Nusrat Jahan",
                "admin@foodexpress.com", adminHash, "01711000001", Role.ADMIN);
        users.save(admin);
        seeded.admin = admin;
    }

    private void loadCustomers() {
        Customer ayesha = customer("Ayesha Rahman", "customer@foodexpress.com", "01712345678");
        address(ayesha, "Home", "Ayesha Rahman", "01712345678",
                "House 42, Road 9/A", "Dhanmondi", "Dhaka", "Ring the bell twice.", true);
        address(ayesha, "Office", "Ayesha Rahman", "01712345678",
                "Level 7, Nitol Tower, 71 Gulshan Avenue", "Gulshan 1", "Dhaka",
                "Ask for reception.", false);
        address(ayesha, "Parents", "Momena Rahman", "01812345678",
                "Flat 5B, Block C, Mirpur DOHS", "Mirpur", "Dhaka", "", false);

        Customer rafid = customer("Rafid Hasan", "rafid@foodexpress.com", "01798765432");
        address(rafid, "Home", "Rafid Hasan", "01798765432",
                "House 18, Sector 11, Road 3", "Uttara", "Dhaka", "Second floor.", true);
        address(rafid, "Office", "Rafid Hasan", "01798765432",
                "Banani Chairman Bari, 4th floor", "Banani", "Dhaka", "", false);

        Customer mim = customer("Tanjila Mim", "mim@foodexpress.com", "01633445566");
        address(mim, "Home", "Tanjila Mim", "01633445566",
                "Apartment 9C, Block D, Bashundhara R/A", "Bashundhara", "Dhaka",
                "Call on arrival.", true);

        seeded.customers.addAll(List.of(ayesha, rafid, mim));
    }

    private Customer customer(String name, String email, String phone) {
        Customer c = new Customer(ids.next(Sequence.USER), name, email, customerHash, phone);
        users.save(c);
        return c;
    }

    private void address(Customer customer, String label, String recipient, String phone,
                         String line, String area, String city, String note, boolean isDefault) {
        Address address = new Address(ids.next(Sequence.ADDRESS), customer.getId(), label,
                recipient, phone, line, area, city);
        address.setDeliveryNote(note);
        address.setDefaultAddress(isDefault);
        customer.addAddress(address);
        if (isDefault) {
            customer.setDefaultAddress(address.getId());
        }
    }

    // =========================================================================
    // Restaurants and their managers
    // =========================================================================

    private void loadRestaurantsAndManagers() {
        seeded.biryaniHouse = restaurant(
                "Dhaka Biryani House", "Biryani",
                "Slow-cooked kacchi, tehari and kebabs from an old Dhaka kitchen.",
                "Dhanmondi", "#C0392B", "🍛", 4.6, 214, 60, 250, 25, 25,
                "Imran Kabir", "manager@foodexpress.com", "01911000011",
                RestaurantApprovalStatus.APPROVED, true);

        seeded.burgerStation = restaurant(
                "Burger Station", "Burgers",
                "Flame-grilled patties, crispy chicken and hand-cut fries.",
                "Banani", "#E67E22", "🍔", 4.4, 168, 50, 200, 15, 20,
                "Sadia Noor", "manager2@foodexpress.com", "01911000012",
                RestaurantApprovalStatus.APPROVED, true);

        seeded.pizzaCorner = restaurant(
                "Pizza Corner", "Pizza",
                "Stone-baked pizza, baked pasta and garlic bread.",
                "Gulshan 2", "#8E44AD", "🍕", 4.5, 191, 70, 350, 22, 24,
                "Tanvir Alam", "manager3@foodexpress.com", "01911000013",
                RestaurantApprovalStatus.APPROVED, true);

        seeded.cafeDhaka = restaurant(
                "Cafe Dhaka", "Cafe and Desserts",
                "Speciality coffee, cakes and all-day snacks.",
                "Uttara", "#16A085", "☕", 4.3, 97, 45, 150, 12, 18,
                "Farhana Haque", "manager4@foodexpress.com", "01911000014",
                RestaurantApprovalStatus.APPROVED, false);

        // Waiting for the admin to approve or reject, so that flow has real data to act on.
        seeded.sultansKebab = restaurant(
                "Sultan's Kebab", "Kebab and Grill",
                "Charcoal-grilled kebab platters. Newly applied to join FoodExpress.",
                "Mohammadpur", "#B7791F", "🍢", 0.0, 0, 65, 300, 25, 26,
                "Zubair Ahmed", "manager5@foodexpress.com", "01911000015",
                RestaurantApprovalStatus.PENDING, false);
    }

    private Restaurant restaurant(String name, String category, String description, String area,
                                  String bannerColor, String glyph, double rating, int ratingCount,
                                  long deliveryFee, long minimumOrder, int prepMinutes,
                                  int deliveryMinutes, String managerName, String managerEmail,
                                  String managerPhone, RestaurantApprovalStatus approval,
                                  boolean open) {
        Restaurant r = new Restaurant(ids.next(Sequence.RESTAURANT), name, category, area, "Dhaka");
        r.setDescription(description);
        r.setBannerColor(bannerColor);
        r.setGlyph(glyph);
        r.setRating(rating, ratingCount);
        r.setDeliveryFee(MoneyUtil.of(deliveryFee));
        r.setMinimumOrder(MoneyUtil.of(minimumOrder));
        r.setPreparationMinutes(prepMinutes);
        r.setDeliveryMinutes(deliveryMinutes);
        r.setApprovalStatus(approval);
        r.setOpen(open);
        r.setPhone(managerPhone);

        RestaurantManager manager = new RestaurantManager(ids.next(Sequence.USER), managerName,
                managerEmail, managerHash, managerPhone);
        manager.setRestaurantId(r.getId());
        users.save(manager);

        r.setManagerId(manager.getId());
        restaurants.save(r);
        return r;
    }

    // =========================================================================
    // Menus
    // =========================================================================

    private void loadMenus() {
        loadBiryaniHouseMenu();
        loadBurgerStationMenu();
        loadPizzaCornerMenu();
        loadCafeDhakaMenu();
        loadSultansKebabMenu();
    }

    private void loadBiryaniHouseMenu() {
        long r = seeded.biryaniHouse.getId();
        long biryani = category(r, "Biryani and Rice", 1);
        long kebab = category(r, "Kebab and Grill", 2);
        long curry = category(r, "Curry", 3);
        long drinks = category(r, "Beverages", 4);

        seeded.kacchi = item(r, biryani, "Kacchi Biryani",
                "Mutton marinated overnight, layered with aromatic basmati and potato.",
                420, "🍛", true, false, true, true);
        item(r, biryani, "Chicken Biryani",
                "Tender chicken cooked with fragrant rice, saffron and fried onion.",
                280, "🍗", false, false, true, true);
        seeded.tehari = item(r, biryani, "Beef Tehari",
                "Classic old Dhaka beef tehari with mustard oil and green chilli.",
                260, "🍚", false, false, true, false);
        item(r, biryani, "Mutton Khichuri",
                "Slow-cooked bhuna khichuri with mutton and ghee.", 340, "🥘",
                false, false, false, false);

        item(r, kebab, "Chicken Tikka Kebab",
                "Char-grilled chicken tikka with mint chutney.", 190, "🍢",
                false, false, true, false);
        item(r, kebab, "Beef Shik Kebab",
                "Minced beef skewers grilled over charcoal.", 210, "🍖",
                false, false, true, false);
        item(r, kebab, "Chicken Reshmi Kebab",
                "Creamy, mildly spiced chicken kebab.", 200, "🍗", false, false, false, false);

        item(r, curry, "Chicken Roast",
                "Whole leg roast in a rich Dhaka-style gravy.", 230, "🍲",
                false, false, false, false);
        item(r, curry, "Beef Bhuna",
                "Dry-cooked beef curry with whole spices.", 250, "🥘", false, false, true, false);

        seeded.borhani = item(r, drinks, "Borhani",
                "Chilled spiced yoghurt drink, the classic biryani companion.",
                70, "🥛", true, true, false, false);
        item(r, drinks, "Soft Drinks",
                "Chilled 500 ml bottle.", 40, "🥤", false, true, false, true);
    }

    private void loadBurgerStationMenu() {
        long r = seeded.burgerStation.getId();
        long burgers = category(r, "Burgers", 1);
        long sides = category(r, "Sides", 2);
        long drinks = category(r, "Drinks", 3);

        seeded.beefBurger = item(r, burgers, "Classic Beef Burger",
                "Flame-grilled beef patty, cheddar, lettuce and house sauce.",
                290, "🍔", true, false, false, true);
        seeded.chickenBurger = item(r, burgers, "Crispy Chicken Burger",
                "Buttermilk-fried chicken thigh with slaw and mayo.",
                260, "🍔", true, false, false, true);
        item(r, burgers, "Double Cheese Burger",
                "Two beef patties with a double layer of cheddar.", 390, "🍔",
                false, false, false, false);
        item(r, burgers, "Spicy Zinger Burger",
                "Hot and crunchy chicken fillet with jalapeno.", 280, "🌶",
                false, false, true, false);
        item(r, burgers, "Veggie Burger",
                "Grilled vegetable and bean patty with garlic aioli.", 220, "🥬",
                false, true, false, false);

        seeded.fries = item(r, sides, "French Fries",
                "Hand-cut fries with peri-peri seasoning.", 120, "🍟",
                true, true, false, true);
        item(r, sides, "Onion Rings",
                "Beer-battered onion rings with dip.", 140, "🧅", false, true, false, false);
        item(r, sides, "Chicken Wings (6 pcs)",
                "Buffalo-glazed wings with blue cheese dip.", 240, "🍗",
                false, false, true, false);

        item(r, drinks, "Soft Drinks",
                "Chilled 500 ml bottle.", 40, "🥤", false, true, false, true);
        item(r, drinks, "Cold Coffee",
                "Iced coffee shaken with milk and a touch of chocolate.", 150, "🧋",
                false, true, false, false);
    }

    private void loadPizzaCornerMenu() {
        long r = seeded.pizzaCorner.getId();
        long pizza = category(r, "Pizza", 1);
        long pasta = category(r, "Pasta and Baked", 2);
        long sides = category(r, "Sides", 3);
        long drinks = category(r, "Beverages", 4);

        seeded.bbqPizza = item(r, pizza, "BBQ Chicken Pizza",
                "Smoky barbecue chicken, red onion and mozzarella.",
                640, "🍕", true, false, false, true);
        seeded.margherita = item(r, pizza, "Margherita Pizza",
                "San Marzano tomato, mozzarella and fresh basil.",
                520, "🍕", true, true, false, true);
        item(r, pizza, "Pepperoni Pizza",
                "Beef pepperoni with a double cheese base.", 690, "🍕",
                false, false, true, false);
        item(r, pizza, "Chicken Supreme Pizza",
                "Chicken, capsicum, olives, mushroom and sweetcorn.", 720, "🍕",
                false, false, false, false);

        seeded.pasta = item(r, pasta, "Creamy Chicken Pasta",
                "Penne in a garlic cream sauce with grilled chicken.",
                380, "🍝", false, false, false, true);
        item(r, pasta, "Beef Lasagna",
                "Layered pasta with slow-cooked beef ragu and bechamel.", 450, "🍝",
                false, false, false, false);

        item(r, sides, "Garlic Bread",
                "Toasted baguette with garlic butter and herbs.", 160, "🥖",
                false, true, false, false);
        item(r, sides, "Cheese Sticks",
                "Deep-fried mozzarella sticks with marinara.", 220, "🧀",
                false, true, false, false);

        item(r, drinks, "Soft Drinks",
                "Chilled 500 ml bottle.", 40, "🥤", false, true, false, true);
        item(r, drinks, "Lemon Iced Tea",
                "Fresh brewed iced tea with lemon.", 130, "🧃", false, true, false, false);
    }

    private void loadCafeDhakaMenu() {
        long r = seeded.cafeDhaka.getId();
        long coffee = category(r, "Coffee", 1);
        long desserts = category(r, "Desserts", 2);
        long snacks = category(r, "Snacks", 3);

        item(r, coffee, "Cappuccino", "Double-shot espresso with steamed milk foam.",
                180, "☕", true, true, false, true);
        item(r, coffee, "Cafe Latte", "Smooth espresso with a generous pour of milk.",
                190, "☕", false, true, false, false);
        item(r, coffee, "Cold Brew", "Steeped for 18 hours and served over ice.",
                210, "🧊", false, true, false, false);

        item(r, desserts, "Chocolate Brownie", "Fudgy brownie with a warm chocolate centre.",
                160, "🍫", true, true, false, true);
        item(r, desserts, "New York Cheesecake", "Baked cheesecake with a berry compote.",
                240, "🍰", false, true, false, false);
        item(r, desserts, "Red Velvet Slice", "Cream cheese frosting on a moist red velvet base.",
                220, "🍰", false, true, false, false);

        item(r, snacks, "Club Sandwich", "Triple-decker chicken sandwich with fries.",
                290, "🥪", false, false, false, true);
        item(r, snacks, "Chicken Puff", "Flaky pastry with a spiced chicken filling.",
                70, "🥟", false, false, false, false);
        item(r, snacks, "Butter Croissant", "Baked fresh every morning.",
                120, "🥐", false, true, false, false);
    }

    private void loadSultansKebabMenu() {
        long r = seeded.sultansKebab.getId();
        long kebab = category(r, "Kebab Platters", 1);
        long rice = category(r, "Rice and Bread", 2);
        long drinks = category(r, "Beverages", 3);

        item(r, kebab, "Chicken Shashlik", "Skewered chicken with capsicum and onion.",
                280, "🍢", true, false, false, true);
        item(r, kebab, "Beef Shik Kebab", "Charcoal-grilled minced beef skewers.",
                240, "🍖", false, false, true, false);
        item(r, kebab, "Mutton Chaap", "Slow-cooked mutton chaap with whole spices.",
                340, "🍖", false, false, true, false);
        item(r, kebab, "Chicken Reshmi Kebab", "Silky, mildly spiced chicken kebab.",
                260, "🍗", false, false, false, false);

        item(r, rice, "Kebab Platter Rice", "Buttered rice served with the platter.",
                150, "🍚", false, true, false, false);
        item(r, rice, "Butter Naan", "Tandoor-baked naan brushed with butter.",
                60, "🫓", false, true, false, false);

        item(r, drinks, "Borhani", "Chilled spiced yoghurt drink.",
                70, "🥛", false, true, false, false);
        item(r, drinks, "Soft Drinks", "Chilled 500 ml bottle.",
                40, "🥤", false, true, false, false);
    }

    private long category(long restaurantId, String name, int order) {
        MenuCategory category = new MenuCategory(
                ids.next(Sequence.MENU_CATEGORY), restaurantId, name, order);
        menus.saveCategory(category);
        return category.getId();
    }

    private MenuItem item(long restaurantId, long categoryId, String name, String description,
                          long price, String glyph, boolean popular, boolean vegetarian,
                          boolean spicy, boolean available) {
        MenuItem menuItem = new MenuItem(ids.next(Sequence.MENU_ITEM), restaurantId, categoryId,
                name, description, MoneyUtil.of(price));
        menuItem.setGlyph(glyph);
        menuItem.setPopular(popular);
        menuItem.setVegetarian(vegetarian);
        menuItem.setSpicy(spicy);
        menuItem.setAvailable(true);
        menuItem.setTimesOrdered(available ? 40 + (int) (price % 37) : 5);
        menus.save(menuItem);
        return menuItem;
    }

    // =========================================================================
    // Riders
    // =========================================================================

    private void loadRiders() {
        seeded.shakib = rider("Shakib Mahmud", "rider@foodexpress.com", "01611000021",
                "Motorcycle", "DHA-M-4471", "Dhanmondi - Gulshan",
                RiderApprovalStatus.APPROVED, true, 4.8, 96, 128, 9840);

        seeded.rakib = rider("Rakib Hossain", "rider2@foodexpress.com", "01611000022",
                "Scooter", "DHA-S-8823", "Uttara - Banani",
                RiderApprovalStatus.APPROVED, false, 4.6, 71, 88, 6720);

        // Waiting for approval, so the admin's approve / suspend flow has real data.
        rider("Nayeem Islam", "rider3@foodexpress.com", "01611000023",
                "Bicycle", "DHA-B-1190", "Mirpur",
                RiderApprovalStatus.PENDING, false, 0.0, 0, 0, 0);
    }

    private Rider rider(String name, String email, String phone, String vehicleType,
                        String vehicleNumber, String zone, RiderApprovalStatus approval,
                        boolean online, double rating, int ratingCount, int deliveries,
                        long earnings) {
        Rider rider = new Rider(ids.next(Sequence.USER), name, email, riderHash, phone,
                vehicleType, vehicleNumber, zone);
        rider.setApprovalStatus(approval);
        rider.setOnline(online);
        rider.setRating(rating, ratingCount);
        rider.setCompletedDeliveries(deliveries);
        rider.setTotalEarnings(MoneyUtil.of(earnings));
        // A rider is both a sign-in account and a delivery profile, stored under the same id.
        users.save(rider);
        riders.save(rider);
        return rider;
    }

    // =========================================================================
    // Coupons
    // =========================================================================

    private void loadCoupons() {
        Coupon welcome = new Coupon(ids.next(Sequence.COUPON), "WELCOME20", CouponType.PERCENTAGE,
                "20% off your order, up to BDT 150.");
        welcome.setPercentage(20);
        welcome.setMaxDiscount(MoneyUtil.of(150));
        welcome.setMinimumOrder(MoneyUtil.ZERO);
        welcome.setUsageCount(38);
        coupons.save(welcome);

        Coupon save100 = new Coupon(ids.next(Sequence.COUPON), "SAVE100", CouponType.FIXED_AMOUNT,
                "BDT 100 off when you spend BDT 500 or more.");
        save100.setAmount(MoneyUtil.of(100));
        save100.setMinimumOrder(MoneyUtil.of(500));
        save100.setUsageCount(21);
        coupons.save(save100);

        Coupon freeDelivery = new Coupon(ids.next(Sequence.COUPON), "FREEDEL",
                CouponType.FREE_DELIVERY, "Removes the delivery fee from your order.");
        freeDelivery.setMinimumOrder(MoneyUtil.of(300));
        freeDelivery.setUsageCount(54);
        coupons.save(freeDelivery);

        // Switched off, so the admin's activate / deactivate action has something to show.
        Coupon eid = new Coupon(ids.next(Sequence.COUPON), "EIDFEAST", CouponType.PERCENTAGE,
                "15% off during the Eid campaign. Currently switched off.");
        eid.setPercentage(15);
        eid.setMaxDiscount(MoneyUtil.of(200));
        eid.setMinimumOrder(MoneyUtil.of(700));
        eid.setActive(false);
        eid.setUsageCount(12);
        coupons.save(eid);
    }

    // =========================================================================
    // Orders
    // =========================================================================

    private void loadOrders() {
        LocalDateTime now = LocalDateTime.now();
        Customer ayesha = seeded.customers.get(0);
        Customer rafid = seeded.customers.get(1);
        Customer mim = seeded.customers.get(2);

        // --- 1. delivered, fully reviewed -----------------------------------
        Order delivered1 = order(ayesha, seeded.biryaniHouse, now.minusDays(6).withHour(13),
                PaymentMethod.CASH_ON_DELIVERY, "WELCOME20",
                line(seeded.kacchi, 2, "Extra potato please."),
                line(seeded.borhani, 2, ""));
        driveToDelivered(delivered1, seeded.shakib, now.minusDays(6).withHour(13));
        review(delivered1, ayesha, ReviewTarget.RESTAURANT, seeded.biryaniHouse.getId(), 5,
                "The kacchi was outstanding and still hot when it arrived.",
                now.minusDays(6).withHour(15));
        review(delivered1, ayesha, ReviewTarget.RIDER, seeded.shakib.getId(), 5,
                "Very polite rider, arrived earlier than the estimate.",
                now.minusDays(6).withHour(15));

        // --- 2. delivered, restaurant review only ---------------------------
        Order delivered2 = order(ayesha, seeded.burgerStation, now.minusDays(3).withHour(20),
                PaymentMethod.CARD_SIMULATION, null,
                line(seeded.beefBurger, 1, "No onion."),
                line(seeded.fries, 2, ""));
        driveToDelivered(delivered2, seeded.rakib, now.minusDays(3).withHour(20));
        review(delivered2, ayesha, ReviewTarget.RESTAURANT, seeded.burgerStation.getId(), 4,
                "Good burger, the fries could have been crispier.",
                now.minusDays(3).withHour(22));

        // --- 3. delivered, reviewed by a second customer --------------------
        Order delivered3 = order(rafid, seeded.pizzaCorner, now.minusDays(2).withHour(19),
                PaymentMethod.MOBILE_BANKING_SIMULATION, "FREEDEL",
                line(seeded.bbqPizza, 1, ""),
                line(seeded.pasta, 1, "Less spicy."));
        driveToDelivered(delivered3, seeded.shakib, now.minusDays(2).withHour(19));
        review(delivered3, rafid, ReviewTarget.RESTAURANT, seeded.pizzaCorner.getId(), 5,
                "Best BBQ chicken pizza in Gulshan, will order again.",
                now.minusDays(2).withHour(21));
        review(delivered3, rafid, ReviewTarget.RIDER, seeded.shakib.getId(), 4,
                "Delivery was smooth.", now.minusDays(2).withHour(21));

        // --- 4. active: on the way ------------------------------------------
        Order onTheWay = order(ayesha, seeded.biryaniHouse, now.minusMinutes(38),
                PaymentMethod.CASH_ON_DELIVERY, null,
                line(seeded.tehari, 1, ""),
                line(seeded.borhani, 1, ""));
        advance(onTheWay, OrderStatus.ACCEPTED, seeded.biryaniHouse.getManagerId(),
                now.minusMinutes(35), "Order accepted by the restaurant.");
        advance(onTheWay, OrderStatus.PREPARING, seeded.biryaniHouse.getManagerId(),
                now.minusMinutes(31), "The kitchen started preparing the food.");
        advance(onTheWay, OrderStatus.READY_FOR_PICKUP, seeded.biryaniHouse.getManagerId(),
                now.minusMinutes(16), "Food is packed and ready.");
        assignRider(onTheWay, seeded.shakib, now.minusMinutes(14));
        advance(onTheWay, OrderStatus.PICKED_UP, seeded.shakib.getId(),
                now.minusMinutes(8), "Rider collected the order.");
        advance(onTheWay, OrderStatus.ON_THE_WAY, seeded.shakib.getId(),
                now.minusMinutes(6), "Rider is on the way to the customer.");
        onTheWay.setEstimatedDeliveryAt(now.plusMinutes(9));

        // --- 5. active: preparing -------------------------------------------
        Order preparing = order(rafid, seeded.burgerStation, now.minusMinutes(17),
                PaymentMethod.CARD_SIMULATION, "SAVE100",
                line(seeded.beefBurger, 2, ""),
                line(seeded.chickenBurger, 1, ""),
                line(seeded.fries, 2, "Extra seasoning."));
        advance(preparing, OrderStatus.ACCEPTED, seeded.burgerStation.getManagerId(),
                now.minusMinutes(15), "Order accepted by the restaurant.");
        advance(preparing, OrderStatus.PREPARING, seeded.burgerStation.getManagerId(),
                now.minusMinutes(11), "The kitchen started preparing the food.");
        preparing.setEstimatedDeliveryAt(now.plusMinutes(21));

        // --- 6. waiting for the restaurant to accept ------------------------
        Order placed = order(mim, seeded.pizzaCorner, now.minusMinutes(4),
                PaymentMethod.CASH_ON_DELIVERY, null,
                line(seeded.margherita, 1, "Cut into 8 slices."),
                line(seeded.pasta, 1, ""));
        placed.setEstimatedDeliveryAt(now.plusMinutes(42));

        // --- 7. ready, waiting for the admin to assign a rider --------------
        Order ready = order(ayesha, seeded.burgerStation, now.minusMinutes(26),
                PaymentMethod.CASH_ON_DELIVERY, "FREEDEL",
                line(seeded.chickenBurger, 2, ""),
                line(seeded.fries, 1, ""));
        advance(ready, OrderStatus.ACCEPTED, seeded.burgerStation.getManagerId(),
                now.minusMinutes(24), "Order accepted by the restaurant.");
        advance(ready, OrderStatus.PREPARING, seeded.burgerStation.getManagerId(),
                now.minusMinutes(21), "The kitchen started preparing the food.");
        advance(ready, OrderStatus.READY_FOR_PICKUP, seeded.burgerStation.getManagerId(),
                now.minusMinutes(3), "Food is packed and ready.");
        ready.setEstimatedDeliveryAt(now.plusMinutes(18));

        // --- 8. accepted, not yet cooking -----------------------------------
        Order accepted = order(mim, seeded.biryaniHouse, now.minusMinutes(9),
                PaymentMethod.MOBILE_BANKING_SIMULATION, null,
                line(seeded.kacchi, 1, ""));
        advance(accepted, OrderStatus.ACCEPTED, seeded.biryaniHouse.getManagerId(),
                now.minusMinutes(7), "Order accepted by the restaurant.");
        accepted.setEstimatedDeliveryAt(now.plusMinutes(41));

        // --- 9. rider assigned, not yet collected ---------------------------
        Order riderAssigned = order(rafid, seeded.pizzaCorner, now.minusMinutes(33),
                PaymentMethod.CARD_SIMULATION, null,
                line(seeded.margherita, 2, ""));
        advance(riderAssigned, OrderStatus.ACCEPTED, seeded.pizzaCorner.getManagerId(),
                now.minusMinutes(31), "Order accepted by the restaurant.");
        advance(riderAssigned, OrderStatus.PREPARING, seeded.pizzaCorner.getManagerId(),
                now.minusMinutes(28), "The kitchen started preparing the food.");
        advance(riderAssigned, OrderStatus.READY_FOR_PICKUP, seeded.pizzaCorner.getManagerId(),
                now.minusMinutes(10), "Food is packed and ready.");
        assignRider(riderAssigned, seeded.rakib, now.minusMinutes(8));
        riderAssigned.setEstimatedDeliveryAt(now.plusMinutes(15));

        // --- 10. cancelled by the customer ----------------------------------
        Order cancelled = order(mim, seeded.burgerStation, now.minusDays(1).withHour(14),
                PaymentMethod.CASH_ON_DELIVERY, null,
                line(seeded.beefBurger, 1, ""));
        cancelled.setCancellationReason("Customer changed their mind.");
        advance(cancelled, OrderStatus.CANCELLED, mim.getId(),
                now.minusDays(1).withHour(14).plusMinutes(3),
                "Cancelled by the customer before preparation started.");
        cancelled.backdateCancellation(now.minusDays(1).withHour(14).plusMinutes(3));

        // --- 11. rejected by the restaurant ---------------------------------
        Order rejected = order(rafid, seeded.biryaniHouse, now.minusDays(4).withHour(23),
                PaymentMethod.CASH_ON_DELIVERY, null,
                line(seeded.kacchi, 3, ""));
        rejected.setCancellationReason("Kitchen closed for the night.");
        advance(rejected, OrderStatus.REJECTED, seeded.biryaniHouse.getManagerId(),
                now.minusDays(4).withHour(23).plusMinutes(6),
                "Rejected: the kitchen had already closed.");
        rejected.backdateCancellation(now.minusDays(4).withHour(23).plusMinutes(6));

        seeded.deliveredOrders.addAll(List.of(delivered1, delivered2, delivered3));
    }

    /** Builds a cart-shaped line description used when seeding an order. */
    private static SeedLine line(MenuItem item, int quantity, String instructions) {
        return new SeedLine(item, quantity, instructions);
    }

    /**
     * Creates a PLACED order with its items, money, payment and first history entry.
     *
     * <p>The totals are computed here with the same rules {@code CheckoutService} applies, so
     * seeded orders and orders placed during the demo are arithmetically identical.</p>
     */
    private Order order(Customer customer, Restaurant restaurant, LocalDateTime placedAt,
                        PaymentMethod method, String couponCode, SeedLine... lines) {
        Address address = customer.getDefaultAddress().orElseThrow(
                () -> new IllegalStateException("Demo customer has no address: " + customer));

        Order order = new Order(ids.next(Sequence.ORDER), ids.nextOrderNumber(),
                customer.getId(), customer.getFullName(),
                restaurant.getId(), restaurant.getName(),
                address.getLabel(), address.getFullAddress(), address.getPhone());
        order.setDeliveryNote(address.getDeliveryNote());

        BigDecimal subtotal = MoneyUtil.ZERO;
        for (SeedLine line : lines) {
            OrderItem orderItem = new OrderItem(ids.next(Sequence.ORDER_ITEM),
                    line.item().getId(), line.item().getName(), line.item().getPrice(),
                    line.quantity(), line.instructions(), line.item().getGlyph());
            order.addItem(orderItem);
            subtotal = MoneyUtil.add(subtotal, orderItem.getLineTotal());
        }

        BigDecimal deliveryFee = restaurant.getDeliveryFee();
        BigDecimal discount = MoneyUtil.ZERO;
        if (couponCode != null) {
            Coupon coupon = coupons.findByCode(couponCode).orElseThrow();
            switch (coupon.getType()) {
                case PERCENTAGE -> discount = MoneyUtil.min(
                        MoneyUtil.percentOf(subtotal, coupon.getPercentage()),
                        coupon.getMaxDiscount() == null ? subtotal : coupon.getMaxDiscount());
                case FIXED_AMOUNT -> discount = MoneyUtil.min(coupon.getAmount(), subtotal);
                case FREE_DELIVERY -> deliveryFee = MoneyUtil.ZERO;
            }
            order.setAppliedCouponCode(coupon.getCode());
        }

        BigDecimal serviceFee = MoneyUtil.min(MoneyUtil.percentOf(subtotal, 5), MoneyUtil.of(30));
        BigDecimal total = MoneyUtil.atLeastZero(
                MoneyUtil.add(MoneyUtil.add(MoneyUtil.subtract(subtotal, discount), deliveryFee),
                        serviceFee));

        order.setSubtotal(subtotal);
        order.setDiscount(discount);
        order.setDeliveryFee(deliveryFee);
        order.setServiceFee(serviceFee);
        order.setGrandTotal(total);
        order.backdate(placedAt, null, null, null, null);
        order.setEstimatedDeliveryAt(placedAt.plusMinutes(restaurant.getEstimatedMinutes()));

        Payment payment = new Payment(ids.next(Sequence.PAYMENT), order.getId(), method, total,
                method.isPaidOnDelivery() ? PaymentStatus.PENDING : PaymentStatus.PAID);
        payment.setTransactionReference(ids.nextTransactionReference());
        payment.backdate(placedAt);
        if (!method.isPaidOnDelivery()) {
            payment.setSettledAt(placedAt);
        }
        order.setPayment(payment);

        order.addStatusHistory(new OrderStatusHistory(ids.next(Sequence.ORDER_STATUS_HISTORY),
                order.getId(), OrderStatus.PLACED, placedAt, customer.getId(),
                "Order placed by the customer."));

        orders.save(order);
        notify(customer.getId(), NotificationType.ORDER_UPDATE, "Order placed",
                "Your order " + order.getOrderNumber() + " has been sent to "
                        + restaurant.getName() + ".", order.getId(), placedAt);
        return order;
    }

    /** Applies one already-legal status change with its history entry, at a given time. */
    private void advance(Order order, OrderStatus status, Long actorId, LocalDateTime when,
                         String note) {
        order.applyStatus(status);
        order.addStatusHistory(new OrderStatusHistory(ids.next(Sequence.ORDER_STATUS_HISTORY),
                order.getId(), status, when, actorId, note));
    }

    /** Creates the assignment and moves the order to RIDER_ASSIGNED. */
    private DeliveryAssignment assignRider(Order order, Rider rider, LocalDateTime when) {
        DeliveryAssignment assignment = new DeliveryAssignment(ids.next(Sequence.ASSIGNMENT),
                order.getId(), order.getOrderNumber(), rider.getId(), order.getRestaurantName(),
                order.getDeliveryAddress(), riderEarningFor(order));
        assignment.backdate(when);
        assignment.acceptAt(when.plusMinutes(1));
        riders.saveAssignment(assignment);

        order.assignRider(rider.getId(), rider.getFullName());
        advance(order, OrderStatus.RIDER_ASSIGNED, rider.getId(), when,
                "Rider " + rider.getFullName() + " assigned to the order.");
        return assignment;
    }

    /** Runs an order all the way through the rider stages to DELIVERED. */
    private void driveToDelivered(Order order, Rider rider, LocalDateTime placedAt) {
        long managerId = order.getRestaurantId() == seeded.biryaniHouse.getId()
                ? seeded.biryaniHouse.getManagerId()
                : order.getRestaurantId() == seeded.burgerStation.getId()
                ? seeded.burgerStation.getManagerId()
                : seeded.pizzaCorner.getManagerId();

        advance(order, OrderStatus.ACCEPTED, managerId, placedAt.plusMinutes(3),
                "Order accepted by the restaurant.");
        advance(order, OrderStatus.PREPARING, managerId, placedAt.plusMinutes(6),
                "The kitchen started preparing the food.");
        advance(order, OrderStatus.READY_FOR_PICKUP, managerId, placedAt.plusMinutes(24),
                "Food is packed and ready.");

        DeliveryAssignment assignment = assignRider(order, rider, placedAt.plusMinutes(26));

        advance(order, OrderStatus.PICKED_UP, rider.getId(), placedAt.plusMinutes(31),
                "Rider collected the order.");
        advance(order, OrderStatus.ON_THE_WAY, rider.getId(), placedAt.plusMinutes(33),
                "Rider is on the way to the customer.");
        advance(order, OrderStatus.DELIVERED, rider.getId(), placedAt.plusMinutes(48),
                "Order delivered to the customer.");

        order.backdate(placedAt, placedAt.plusMinutes(3), placedAt.plusMinutes(24),
                placedAt.plusMinutes(31), placedAt.plusMinutes(48));
        assignment.setPickedUpAt(placedAt.plusMinutes(31));
        assignment.setDeliveredAt(placedAt.plusMinutes(48));

        // Cash is collected by the rider on delivery.
        Payment payment = order.getPayment();
        if (payment.getMethod().isPaidOnDelivery()) {
            payment.setStatus(PaymentStatus.PAID);
            payment.setSettledAt(placedAt.plusMinutes(48));
        }

        notify(order.getCustomerId(), NotificationType.DELIVERY, "Order delivered",
                "Your order " + order.getOrderNumber() + " was delivered. Enjoy your meal.",
                order.getId(), placedAt.plusMinutes(48));
    }

    /** Rider earning for one delivery: the delivery fee plus a flat demo bonus. */
    private BigDecimal riderEarningFor(Order order) {
        return MoneyUtil.add(
                MoneyUtil.isPositive(order.getDeliveryFee()) ? order.getDeliveryFee()
                        : MoneyUtil.of(40),
                MoneyUtil.of(20));
    }

    private void review(Order order, Customer customer, ReviewTarget target, long targetId,
                        int rating, String comment, LocalDateTime when) {
        Review review = new Review(ids.next(Sequence.REVIEW), order.getId(),
                order.getOrderNumber(), customer.getId(), customer.getFullName(),
                target, targetId, rating, comment);
        review.backdate(when);
        reviews.save(review);
    }

    private void notify(long userId, NotificationType type, String title, String message,
                        Long orderId, LocalDateTime when) {
        Notification notification = new Notification(ids.next(Sequence.NOTIFICATION), userId,
                type, title, message, orderId);
        notification.backdate(when);
        notifications.save(notification);
    }

    // =========================================================================
    // Complaints and promotional notifications
    // =========================================================================

    private void loadComplaints() {
        LocalDateTime now = LocalDateTime.now();
        Customer ayesha = seeded.customers.get(0);
        Customer rafid = seeded.customers.get(1);
        Customer mim = seeded.customers.get(2);

        Order delivered2 = seeded.deliveredOrders.get(1);
        complaint(delivered2, ayesha, "Fries arrived cold",
                "The burger was fine but the fries were cold and soft by the time they arrived.",
                ComplaintStatus.RESOLVED,
                "Apologised to the customer and refunded the side item as demo credit.",
                now.minusDays(3).withHour(23));

        Order delivered3 = seeded.deliveredOrders.get(2);
        complaint(delivered3, rafid, "Missing garlic dip",
                "The pizza was great but the garlic dip listed on the receipt was not in the bag.",
                ComplaintStatus.IN_REVIEW, "", now.minusDays(2).withHour(22));

        complaint(null, mim, "App showed the restaurant as open",
                "Burger Station appeared open but the order was cancelled minutes later.",
                ComplaintStatus.OPEN, "", now.minusDays(1).withHour(15));
    }

    private void complaint(Order order, Customer customer, String subject, String details,
                           ComplaintStatus status, String resolution, LocalDateTime when) {
        Complaint complaint = new Complaint(ids.next(Sequence.COMPLAINT),
                order == null ? null : order.getId(),
                order == null ? null : order.getOrderNumber(),
                customer.getId(), customer.getFullName(), subject, details);
        complaint.backdate(when);
        complaint.setResolutionNote(resolution);
        complaint.setStatus(status);
        store.complaints().put(complaint.getId(), complaint);
        store.complaintList().add(complaint);
    }

    /** A few non-order notifications so every inbox has something in it. */
    private void loadPromotionalNotifications() {
        LocalDateTime now = LocalDateTime.now();

        for (Customer customer : seeded.customers) {
            notify(customer.getId(), NotificationType.PROMOTION, "WELCOME20 is waiting for you",
                    "Use code WELCOME20 at checkout for 20% off, up to BDT 150.",
                    null, now.minusHours(20));
        }

        notify(seeded.biryaniHouse.getManagerId(), NotificationType.SYSTEM,
                "Weekly sales summary is ready",
                "Your restaurant completed its best week so far. Open Sales analytics for the "
                        + "breakdown.", null, now.minusHours(9));

        notify(seeded.burgerStation.getManagerId(), NotificationType.SYSTEM,
                "New review received",
                "A customer left a 4-star review on order FE-2002.", null, now.minusDays(3));

        notify(seeded.shakib.getId(), NotificationType.DELIVERY, "You are online",
                "You are visible to dispatch and can receive delivery assignments.",
                null, now.minusHours(2));

        notify(seeded.rakib.getId(), NotificationType.ACCOUNT, "Weekly earnings paid out",
                "Your demo earnings for last week have been credited.", null, now.minusDays(1));

        notify(seeded.admin.getId(), NotificationType.SYSTEM, "1 restaurant awaiting approval",
                "Sultan's Kebab has applied to join FoodExpress and is waiting for review.",
                null, now.minusHours(5));

        notify(seeded.admin.getId(), NotificationType.SYSTEM, "1 rider awaiting approval",
                "Nayeem Islam has applied as a rider and is waiting for approval.",
                null, now.minusHours(5));
    }

    // =========================================================================
    // Helper types
    // =========================================================================

    /** One line of a seeded order, before it becomes an immutable {@link OrderItem}. */
    private record SeedLine(MenuItem item, int quantity, String instructions) {
    }

    /** References to seeded entities, so later steps can wire orders to real ids. */
    private static final class Seeded {
        private User admin;
        private final List<Customer> customers = new ArrayList<>();
        private final List<Order> deliveredOrders = new ArrayList<>();

        private Restaurant biryaniHouse;
        private Restaurant burgerStation;
        private Restaurant pizzaCorner;
        private Restaurant cafeDhaka;
        private Restaurant sultansKebab;

        private Rider shakib;
        private Rider rakib;

        private MenuItem kacchi;
        private MenuItem tehari;
        private MenuItem borhani;
        private MenuItem beefBurger;
        private MenuItem chickenBurger;
        private MenuItem fries;
        private MenuItem bbqPizza;
        private MenuItem margherita;
        private MenuItem pasta;
    }
}
