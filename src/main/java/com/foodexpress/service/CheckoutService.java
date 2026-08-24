package com.foodexpress.service;

import java.time.LocalDateTime;

import com.foodexpress.dto.CartTotals;
import com.foodexpress.dto.CouponApplication;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Address;
import com.foodexpress.model.Cart;
import com.foodexpress.model.CartItem;
import com.foodexpress.model.Customer;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.OrderStatusHistory;
import com.foodexpress.model.Payment;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.repository.MenuItemRepository;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.validation.Validators;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns a cart into an order.
 *
 * <p>Placement is the moment prices stop being live: every line is copied into an immutable
 * {@link OrderItem}, and every figure is recalculated here from the cart rather than taken from
 * the screen. A later menu edit can never rewrite what the customer was charged.</p>
 *
 * <p>Payment is a simulation. No gateway is contacted and no card details are requested, held
 * or stored anywhere in the application.</p>
 */
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartService cartService;
    private final CouponService couponService;
    private final RestaurantService restaurantService;
    private final NotificationService notificationService;
    private final OrderRepository orders;
    private final MenuItemRepository menus;
    private final IdGenerator ids;

    public CheckoutService(CartService cartService, CouponService couponService,
                           RestaurantService restaurantService,
                           NotificationService notificationService, OrderRepository orders,
                           MenuItemRepository menus, IdGenerator ids) {
        this.cartService = cartService;
        this.couponService = couponService;
        this.restaurantService = restaurantService;
        this.notificationService = notificationService;
        this.orders = orders;
        this.menus = menus;
        this.ids = ids;
    }

    /**
     * Places the customer's cart as an order.
     *
     * <p>In one operation this: validates the cart is still orderable, recomputes every figure,
     * builds the order with immutable item snapshots, records the PLACED history entry,
     * simulates the payment, clears the cart, and notifies the customer and the restaurant.</p>
     *
     * @throws BusinessRuleException when the cart is empty, the restaurant has closed, the
     *         minimum order is not met, an item has sold out, or the payment simulation fails
     */
    public Order placeOrder(Customer customer, PlaceOrderRequest request) {
        Cart cart = cartService.cartOf(customer.getId());

        if (cart.isEmpty()) {
            throw new BusinessRuleException("Your cart is empty. Add some food before checking out.");
        }
        Validators.requirePresent(request.paymentMethod(), "A payment method");

        Restaurant restaurant = restaurantService.require(cart.getRestaurantId());
        requireStillOrderable(cart, restaurant);

        Address address = customer.findAddress(request.addressId()).orElseThrow(
                () -> new NotFoundException("Choose a delivery address before placing the order."));

        String shortfall = cartService.minimumOrderShortfall(customer.getId());
        if (shortfall != null) {
            throw new BusinessRuleException(shortfall);
        }

        // Check the coupon first. Recomputing the totals would quietly drop one that has
        // stopped qualifying, and the customer would then be charged more than the cart
        // screen showed them. This turns that into a refusal they can see.
        CouponApplication coupon =
                couponService.requireApplicable(cart.getAppliedCouponCode(), cart.getSubtotal());

        // Recompute everything from the cart. Nothing supplied by the UI is trusted.
        CartTotals totals = cartService.totalsFor(customer.getId());

        Order order = buildOrder(customer, restaurant, address, request, cart, totals);
        simulatePayment(order, request);

        orders.save(order);
        recordItemPopularity(cart);

        if (coupon.accepted()) {
            couponService.recordUsage(coupon.code());
        }
        cartService.clear(customer.getId());

        announcePlacement(order);
        log.info("Order {} placed by {} at {} for {}", order.getOrderNumber(),
                customer.getEmail(), restaurant.getName(),
                MoneyUtil.format(order.getGrandTotal()));
        return order;
    }

    // =========================================================================
    // Building the order
    // =========================================================================

    private Order buildOrder(Customer customer, Restaurant restaurant, Address address,
                             PlaceOrderRequest request, Cart cart, CartTotals totals) {
        Order order = new Order(ids.next(Sequence.ORDER), ids.nextOrderNumber(),
                customer.getId(), customer.getFullName(),
                restaurant.getId(), restaurant.getName(),
                address.getLabel(), address.getFullAddress(), address.getPhone());

        order.setDeliveryNote(request.deliveryNote() == null || request.deliveryNote().isBlank()
                ? address.getDeliveryNote()
                : request.deliveryNote().trim());

        // Immutable name and price snapshots, taken now and never rewritten.
        for (CartItem line : cart.getItems()) {
            order.addItem(OrderItem.fromCartItem(ids.next(Sequence.ORDER_ITEM), line));
        }

        order.setSubtotal(totals.subtotal());
        order.setDiscount(totals.discount());
        order.setDeliveryFee(totals.deliveryFee());
        order.setServiceFee(totals.serviceFee());
        order.setGrandTotal(totals.grandTotal());
        order.setAppliedCouponCode(totals.appliedCouponCode());

        order.setEstimatedDeliveryAt(
                LocalDateTime.now().plusMinutes(restaurant.getEstimatedMinutes()));

        order.addStatusHistory(new OrderStatusHistory(ids.next(Sequence.ORDER_STATUS_HISTORY),
                order.getId(), OrderStatus.PLACED, LocalDateTime.now(), customer.getId(),
                "Order placed by the customer."));

        return order;
    }

    /**
     * Simulates the payment.
     *
     * <p>Cash on delivery stays {@code PENDING} until the rider completes the delivery. The
     * card and mobile-banking options settle immediately with a locally generated reference.
     * A demo option forces a failure so the failed-payment path can be shown.</p>
     */
    private void simulatePayment(Order order, PlaceOrderRequest request) {
        PaymentMethod method = request.paymentMethod();

        Payment payment = new Payment(ids.next(Sequence.PAYMENT), order.getId(), method,
                order.getGrandTotal(), PaymentStatus.PENDING);
        payment.setTransactionReference(ids.nextTransactionReference());
        order.setPayment(payment);

        if (method.isPaidOnDelivery()) {
            // Nothing to settle now; the rider collects the cash on delivery.
            return;
        }

        if (request.simulateFailure()) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Demo payment declined by the simulated issuer.");
            throw new BusinessRuleException(
                    "The simulated payment was declined. No order has been placed. "
                            + "Try a different payment method, or choose cash on delivery.");
        }

        payment.setStatus(PaymentStatus.PAID);
    }

    /** Keeps the "most ordered" figures honest so the sales summary reflects real activity. */
    private void recordItemPopularity(Cart cart) {
        for (CartItem line : cart.getItems()) {
            menus.findById(line.getMenuItemId()).ifPresent(item -> {
                item.recordOrdered(line.getQuantity());
                menus.save(item);
            });
        }
    }

    private void announcePlacement(Order order) {
        notificationService.notifyCustomer(order, NotificationType.ORDER_UPDATE, "Order placed",
                "Order " + order.getOrderNumber() + " has been sent to "
                        + order.getRestaurantName() + ". We will tell you when it is accepted.");

        notificationService.notifyRestaurant(order, NotificationType.ORDER_UPDATE,
                "New order received",
                "Order " + order.getOrderNumber() + " from " + order.getCustomerName()
                        + " is waiting for you to accept it.");

        if (order.getPayment() != null && order.getPayment().isPaid()) {
            notificationService.notifyCustomer(order, NotificationType.PAYMENT, "Payment received",
                    "Your simulated payment of " + MoneyUtil.format(order.getGrandTotal())
                            + " for order " + order.getOrderNumber() + " was successful.");
        }
    }

    // =========================================================================
    // Guards
    // =========================================================================

    /**
     * Re-checks between the cart screen and placement that the restaurant is still open and
     * every item is still on sale, since a manager could have changed either in the meantime.
     */
    private void requireStillOrderable(Cart cart, Restaurant restaurant) {
        if (!restaurant.isAcceptingOrders()) {
            throw new BusinessRuleException(restaurant.getName()
                    + " has closed since you started your order, so it cannot be placed now.");
        }

        for (CartItem line : cart.getItems()) {
            MenuItem item = menus.findById(line.getMenuItemId()).orElseThrow(
                    () -> new BusinessRuleException(line.getItemName()
                            + " is no longer on the menu. Please remove it from your cart."));
            if (!item.isAvailable()) {
                throw new BusinessRuleException(item.getName()
                        + " has sold out. Please remove it from your cart to continue.");
            }
        }
    }
}
