package com.example.shopapi.order;

import com.example.shopapi.brand.Brand;
import com.example.shopapi.brand.BrandRepository;
import com.example.shopapi.cart.entities.Cart;
import com.example.shopapi.cart.entities.CartItem;
import com.example.shopapi.cart.repositories.CartRepository;
import com.example.shopapi.category.Category;
import com.example.shopapi.category.CategoryRepository;
import com.example.shopapi.checkout.dto.CheckoutRequest;
import com.example.shopapi.common.exception.business.ReturnStatusException;
import com.example.shopapi.order.dto.CustomerOrderResponse;
import com.example.shopapi.order.enums.CustomerOrderStatus;
import com.example.shopapi.order.services.CustomerOrderFacade;
import com.example.shopapi.payment.PaymentFacade;
import com.example.shopapi.payment.enums.PaymentMethod;
import com.example.shopapi.payment.enums.PaymentStatus;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.repositories.ProductRepository;
import com.example.shopapi.productVariant.entities.ProductVariant;
import com.example.shopapi.productVariant.repositories.ProductVariantRepository;
import com.example.shopapi.returnProducts.ReturnFacade;
import com.example.shopapi.returnProducts.ReturnFilter;
import com.example.shopapi.returnProducts.ReturnStatus;
import com.example.shopapi.returnProducts.dto.ReturnRequestCreate;
import com.example.shopapi.returnProducts.dto.ReturnResponse;
import com.example.shopapi.shipment.ShipmentFacade;
import com.example.shopapi.shipment.ShipmentRepository;
import com.example.shopapi.shipment.ShipmentStatus;
import com.example.shopapi.shipment.dto.ShipRequest;
import com.example.shopapi.testconfig.IntegrationTest;
import com.example.shopapi.testdata.TestDataFactory;
import com.example.shopapi.user.CustomUserPrincipal;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.entities.UserAddress;
import com.example.shopapi.user.enums.UserRole;
import com.example.shopapi.user.repositories.UserAddressRepository;
import com.example.shopapi.user.repositories.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

/**
 * Runs WITHOUT a surrounding transaction (like production, where
 * open-in-view is off): every facade call commits on its own, so lost
 * updates and lazy-loading problems in facades show up here.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OrderLifecycleTest extends IntegrationTest {

    private static final int INITIAL_STOCK = 10;
    private static final int QUANTITY = 2;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserAddressRepository userAddressRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductVariantRepository variantRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private ShipmentRepository shipmentRepository;

    @Autowired
    private CustomerOrderFacade orderFacade;

    @Autowired
    private PaymentFacade paymentFacade;

    @Autowired
    private ShipmentFacade shipmentFacade;

    @Autowired
    private ReturnFacade returnFacade;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User customer;
    private User admin;
    private Long variantId;

    @BeforeEach
    void setUp() {
        customer = saveUser("customer", UserRole.USER);
        admin = saveUser("admin", UserRole.ADMIN);

        saveAddress(customer);

        variantId = saveVariant();
        saveCart(customer, variantId);
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();

        jdbcTemplate.execute(
                "TRUNCATE TABLE users, brands, categories RESTART IDENTITY CASCADE"
        );
    }

    @Test
    void should_complete_full_order_lifecycle_and_return() {
        authenticateAs(customer);

        Long orderId = orderFacade.createOrder(checkoutRequest()).id();

        CustomerOrderResponse created = orderFacade.getOrderById(orderId);
        assertThat(created.status()).isEqualTo(CustomerOrderStatus.PENDING);
        assertThat(stock()).isEqualTo(INITIAL_STOCK);
        assertThat(reserved()).isEqualTo(QUANTITY);

        paymentFacade.pay(orderId);

        CustomerOrderResponse paid = orderFacade.getOrderById(orderId);
        assertThat(paid.status()).isEqualTo(CustomerOrderStatus.PAID);
        assertThat(paid.paymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(stock()).isEqualTo(INITIAL_STOCK - QUANTITY);
        assertThat(reserved()).isZero();

        Long shipmentId = shipmentRepository
                .findByOrderId(orderId)
                .orElseThrow()
                .getId();

        authenticateAs(admin);
        shipmentFacade.process(shipmentId);
        shipmentFacade.ship(shipmentId, new ShipRequest("DHL", "TRACK-123"));
        shipmentFacade.deliver(shipmentId);

        authenticateAs(customer);
        CustomerOrderResponse delivered = orderFacade.getOrderById(orderId);
        assertThat(delivered.status()).isEqualTo(CustomerOrderStatus.DELIVERED);
        assertThat(delivered.shipmentStatus()).isEqualTo(ShipmentStatus.DELIVERED);

        ReturnResponse requested = returnFacade.create(
                orderId,
                new ReturnRequestCreate("Does not fit")
        );
        assertThat(requested.status()).isEqualTo(ReturnStatus.REQUESTED);
        assertThat(orderFacade.getOrderById(orderId).status())
                .isEqualTo(CustomerOrderStatus.RETURN_REQUESTED);

        authenticateAs(admin);
        returnFacade.approve(requested.id());
        returnFacade.complete(requested.id());

        authenticateAs(customer);
        CustomerOrderResponse finished = orderFacade.getOrderById(orderId);
        assertThat(finished.status()).isEqualTo(CustomerOrderStatus.RETURNED);
        assertThat(finished.paymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(finished.returnStatus()).isEqualTo(ReturnStatus.COMPLETED);
        assertThat(stock()).isEqualTo(INITIAL_STOCK);
    }

    @Test
    void should_restore_stock_and_refund_when_paid_order_is_cancelled() {
        authenticateAs(customer);

        Long orderId = orderFacade.createOrder(checkoutRequest()).id();
        paymentFacade.pay(orderId);

        assertThat(stock()).isEqualTo(INITIAL_STOCK - QUANTITY);

        orderFacade.cancelOrder(orderId);

        CustomerOrderResponse cancelled = orderFacade.getOrderById(orderId);
        assertThat(cancelled.status()).isEqualTo(CustomerOrderStatus.CANCELLED);
        assertThat(cancelled.paymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(stock()).isEqualTo(INITIAL_STOCK);
        assertThat(reserved()).isZero();
    }

    @Test
    void should_release_reservation_when_pending_order_is_cancelled() {
        authenticateAs(customer);

        Long orderId = orderFacade.createOrder(checkoutRequest()).id();

        assertThat(reserved()).isEqualTo(QUANTITY);

        orderFacade.cancelOrder(orderId);

        CustomerOrderResponse cancelled = orderFacade.getOrderById(orderId);
        assertThat(cancelled.status()).isEqualTo(CustomerOrderStatus.CANCELLED);
        assertThat(stock()).isEqualTo(INITIAL_STOCK);
        assertThat(reserved()).isZero();
    }

    // ---------- helpers ----------

    private CheckoutRequest checkoutRequest() {
        return new CheckoutRequest(null, PaymentMethod.CARD);
    }

    private int stock() {
        return variantRepository.findById(variantId)
                .orElseThrow()
                .getStockQuantity();
    }

    private int reserved() {
        return variantRepository.findById(variantId)
                .orElseThrow()
                .getReservedQuantity();
    }

    private void authenticateAs(User user) {
        CustomUserPrincipal principal = new CustomUserPrincipal(user);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.getAuthorities()
                )
        );
    }

    private User saveUser(String name, UserRole role) {
        User user = TestDataFactory.validUser(passwordEncoder);
        user.setUsername(name);
        user.setEmail(name + "@test.com");
        user.setRole(role);

        return userRepository.saveAndFlush(user);
    }

    private void saveAddress(User user) {
        UserAddress address = new UserAddress();
        address.setUser(user);
        address.setCountry("Lithuania");
        address.setCity("Vilnius");
        address.setStreet("Gedimino");
        address.setHouse("1");
        address.setPostalCode("01103");
        address.setPrimaryAddress(true);

        userAddressRepository.saveAndFlush(address);
    }

    private Long saveVariant() {
        Brand brand = new Brand();
        brand.setName("Brand " + UUID.randomUUID());
        brand = brandRepository.saveAndFlush(brand);

        Category category = new Category();
        category.setName("Category " + UUID.randomUUID());
        category = categoryRepository.saveAndFlush(category);

        Product product = new Product();
        product.setName("Product " + UUID.randomUUID());
        product.setSku("P-" + UUID.randomUUID());
        product.setBrand(brand);
        product.setCategory(category);
        product.setPrice(new BigDecimal("100.00"));

        ProductVariant variant = new ProductVariant();
        variant.setSku("V-" + UUID.randomUUID());
        variant.setPrice(new BigDecimal("100.00"));
        variant.setStockQuantity(INITIAL_STOCK);
        product.addVariant(variant);

        return productRepository.saveAndFlush(product)
                .getVariants()
                .get(0)
                .getId();
    }

    private void saveCart(User user, Long variantId) {
        CartItem item = new CartItem();
        item.setVariant(variantRepository.getReferenceById(variantId));
        item.setQuantity(QUANTITY);

        Cart cart = new Cart();
        cart.setUser(user);
        cart.addItem(item);

        cartRepository.saveAndFlush(cart);
    }

    @Test
    void should_cancel_return_reopen_it_and_store_rejection_reason() {
        Long orderId = deliveredOrder();

        authenticateAs(customer);
        ReturnResponse first = returnFacade.create(
                orderId,
                new ReturnRequestCreate("Changed my mind")
        );

        returnFacade.cancel(first.id());

        CustomerOrderResponse afterCancel = orderFacade.getOrderById(orderId);
        assertThat(afterCancel.status()).isEqualTo(CustomerOrderStatus.DELIVERED);
        assertThat(afterCancel.returnStatus()).isEqualTo(ReturnStatus.CANCELLED);

        authenticateAs(admin);
        assertThatThrownBy(() -> returnFacade.approve(first.id()))
                .isInstanceOf(ReturnStatusException.class);

        authenticateAs(customer);
        ReturnResponse reopened = returnFacade.create(
                orderId,
                new ReturnRequestCreate("Item is damaged")
        );
        assertThat(reopened.id()).isEqualTo(first.id());
        assertThat(reopened.status()).isEqualTo(ReturnStatus.REQUESTED);

        authenticateAs(admin);
        returnFacade.reject(reopened.id(), "No visible damage");

        authenticateAs(customer);
        ReturnResponse rejected = returnFacade
                .getMyReturns(new ReturnFilter(), PageRequest.of(0, 10))
                .getContent()
                .get(0);

        assertThat(rejected.status()).isEqualTo(ReturnStatus.REJECTED);
        assertThat(rejected.rejectionReason()).isEqualTo("No visible damage");
        assertThat(orderFacade.getOrderById(orderId).status())
                .isEqualTo(CustomerOrderStatus.DELIVERED);
    }

    private Long deliveredOrder() {
        authenticateAs(customer);
        Long orderId = orderFacade.createOrder(checkoutRequest()).id();
        paymentFacade.pay(orderId);

        Long shipmentId = shipmentRepository
                .findByOrderId(orderId)
                .orElseThrow()
                .getId();

        authenticateAs(admin);
        shipmentFacade.process(shipmentId);
        shipmentFacade.ship(shipmentId, new ShipRequest("DHL", "TRACK-123"));
        shipmentFacade.deliver(shipmentId);

        return orderId;
    }
}