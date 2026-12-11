package com.example.shopapi.promotion;

import com.example.shopapi.brand.Brand;
import com.example.shopapi.brand.BrandRepository;
import com.example.shopapi.cart.entities.Cart;
import com.example.shopapi.cart.entities.CartItem;
import com.example.shopapi.cart.repositories.CartRepository;
import com.example.shopapi.category.Category;
import com.example.shopapi.category.CategoryRepository;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.repositories.ProductRepository;
import com.example.shopapi.productVariant.entities.ProductVariant;
import com.example.shopapi.promotion.calculation.CartItemPrice;
import com.example.shopapi.promotion.calculation.CartItemPricingService;
import com.example.shopapi.promotion.calculation.CartPriceResult;
import com.example.shopapi.promotion.calculation.CartPricingService;
import com.example.shopapi.promotion.context.PromotionContextBuilder;
import com.example.shopapi.promotion.engine.PromotionContext;
import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.enums.PromotionActionType;
import com.example.shopapi.promotion.enums.PromotionRuleType;
import com.example.shopapi.promotion.enums.PromotionStatus;
import com.example.shopapi.promotion.enums.PromotionTargetType;
import com.example.shopapi.promotion.repositories.PromotionRepository;
import com.example.shopapi.testconfig.IntegrationTest;
import com.example.shopapi.testdata.TestDataFactory;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PromotionTargetPricingTest extends IntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PromotionRepository promotionRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private PromotionContextBuilder contextBuilder;

    @Autowired
    private CartPricingService cartPricingService;

    @Autowired
    private CartItemPricingService cartItemPricingService;

    @Test
    void should_apply_brand_promotion_only_to_items_of_that_brand() {
        User user = saveUser();
        Category category = saveCategory();
        Brand brandA = saveBrand();
        Brand brandB = saveBrand();

        ProductVariant variantA = saveVariant(brandA, category, "100.00");
        ProductVariant variantB = saveVariant(brandB, category, "50.00");

        savePromotion(
                PromotionActionType.PERCENT_DISCOUNT,
                "10",
                PromotionTargetType.BRAND,
                brandA.getId()
        );

        Cart cart = saveCart(user, variantA, 1, variantB, 1);

        CartPriceResult result = price(user, cart);

        assertThat(result.subtotal()).isEqualByComparingTo("150.00");
        assertThat(result.discountAmount()).isEqualByComparingTo("10.00");
        assertThat(result.total()).isEqualByComparingTo("140.00");

        assertThat(itemPrice(cart, result, variantA).subtotal())
                .isEqualByComparingTo("90.00");
        assertThat(itemPrice(cart, result, variantB).subtotal())
                .isEqualByComparingTo("50.00");
    }

    @Test
    void should_not_apply_brand_promotion_when_cart_has_no_such_brand() {
        User user = saveUser();
        Category category = saveCategory();
        Brand promotedBrand = saveBrand();
        Brand otherBrand = saveBrand();

        ProductVariant variant = saveVariant(otherBrand, category, "80.00");

        savePromotion(
                PromotionActionType.PERCENT_DISCOUNT,
                "10",
                PromotionTargetType.BRAND,
                promotedBrand.getId()
        );

        Cart cart = saveCart(user, variant, 1);

        CartPriceResult result = price(user, cart);

        assertThat(result.appliedPromotions()).isEmpty();
        assertThat(result.discountAmount()).isEqualByComparingTo("0");
        assertThat(result.total()).isEqualByComparingTo("80.00");
    }

    @Test
    void should_cap_fixed_promotion_by_subtotal_of_target_items() {
        User user = saveUser();
        Category category = saveCategory();
        Brand brandA = saveBrand();
        Brand brandB = saveBrand();

        ProductVariant variantA = saveVariant(brandA, category, "30.00");
        ProductVariant variantB = saveVariant(brandB, category, "70.00");

        savePromotion(
                PromotionActionType.FIXED_DISCOUNT,
                "100",
                PromotionTargetType.BRAND,
                brandA.getId()
        );

        Cart cart = saveCart(user, variantA, 1, variantB, 1);

        CartPriceResult result = price(user, cart);

        assertThat(result.discountAmount()).isEqualByComparingTo("30.00");
        assertThat(result.total()).isEqualByComparingTo("70.00");

        assertThat(itemPrice(cart, result, variantA).subtotal())
                .isEqualByComparingTo("0.00");
        assertThat(itemPrice(cart, result, variantB).subtotal())
                .isEqualByComparingTo("70.00");
    }

    @Test
    void should_apply_category_promotion_only_to_items_of_that_category() {
        User user = saveUser();
        Brand brand = saveBrand();
        Category promotedCategory = saveCategory();
        Category otherCategory = saveCategory();

        ProductVariant promoted = saveVariant(brand, promotedCategory, "200.00");
        ProductVariant other = saveVariant(brand, otherCategory, "100.00");

        savePromotion(
                PromotionActionType.PERCENT_DISCOUNT,
                "20",
                PromotionTargetType.CATEGORY,
                promotedCategory.getId()
        );

        Cart cart = saveCart(user, promoted, 1, other, 1);

        CartPriceResult result = price(user, cart);

        assertThat(result.discountAmount()).isEqualByComparingTo("40.00");
        assertThat(result.total()).isEqualByComparingTo("260.00");
    }

    @Test
    void should_apply_promotion_for_all_items() {
        User user = saveUser();
        Category category = saveCategory();
        Brand brandA = saveBrand();
        Brand brandB = saveBrand();

        ProductVariant variantA = saveVariant(brandA, category, "100.00");
        ProductVariant variantB = saveVariant(brandB, category, "50.00");

        savePromotion(
                PromotionActionType.PERCENT_DISCOUNT,
                "10",
                PromotionTargetType.ALL,
                null
        );

        Cart cart = saveCart(user, variantA, 1, variantB, 1);

        CartPriceResult result = price(user, cart);

        assertThat(result.discountAmount()).isEqualByComparingTo("15.00");
        assertThat(result.total()).isEqualByComparingTo("135.00");
    }

    // ---------- helpers ----------

    private CartPriceResult price(User user, Cart cart) {
        PromotionContext context =
                contextBuilder.build(user, cart, null, null);

        return cartPricingService.calculate(cart, context);
    }

    private CartItemPrice itemPrice(
            Cart cart,
            CartPriceResult result,
            ProductVariant variant
    ) {
        CartItem item = cart.getItems().stream()
                .filter(i -> i.getVariant().getId().equals(variant.getId()))
                .findFirst()
                .orElseThrow();

        return cartItemPricingService.calculate(item, result, cart);
    }

    private User saveUser() {
        return userRepository.saveAndFlush(
                TestDataFactory.validUser(passwordEncoder)
        );
    }

    private Brand saveBrand() {
        Brand brand = new Brand();
        brand.setName("Brand " + UUID.randomUUID());
        return brandRepository.saveAndFlush(brand);
    }

    private Category saveCategory() {
        Category category = new Category();
        category.setName("Category " + UUID.randomUUID());
        return categoryRepository.saveAndFlush(category);
    }

    private ProductVariant saveVariant(
            Brand brand,
            Category category,
            String price
    ) {
        Product product = new Product();
        product.setName("Product " + UUID.randomUUID());
        product.setSku("P-" + UUID.randomUUID());
        product.setBrand(brand);
        product.setCategory(category);
        product.setPrice(new BigDecimal(price));

        ProductVariant variant = new ProductVariant();
        variant.setSku("V-" + UUID.randomUUID());
        variant.setPrice(new BigDecimal(price));
        product.addVariant(variant);

        Product saved = productRepository.saveAndFlush(product);

        return saved.getVariants().get(0);
    }

    private Cart saveCart(
            User user,
            ProductVariant variant,
            int quantity
    ) {
        Cart cart = new Cart();
        cart.setUser(user);
        cart.addItem(cartItem(variant, quantity));

        return cartRepository.saveAndFlush(cart);
    }

    private Cart saveCart(
            User user,
            ProductVariant first,
            int firstQuantity,
            ProductVariant second,
            int secondQuantity
    ) {
        Cart cart = new Cart();
        cart.setUser(user);
        cart.addItem(cartItem(first, firstQuantity));
        cart.addItem(cartItem(second, secondQuantity));

        return cartRepository.saveAndFlush(cart);
    }

    private CartItem cartItem(ProductVariant variant, int quantity) {
        CartItem item = new CartItem();
        item.setVariant(variant);
        item.setQuantity(quantity);
        return item;
    }

    private Promotion savePromotion(
            PromotionActionType action,
            String value,
            PromotionTargetType targetType,
            Long targetId
    ) {
        Promotion promotion = new Promotion();
        promotion.setName("Test promotion " + UUID.randomUUID());
        promotion.setStatus(PromotionStatus.ACTIVE);
        promotion.setStartsAt(LocalDateTime.now().minusDays(1));
        promotion.setEndsAt(LocalDateTime.now().plusDays(1));
        promotion.setPriority(0);
        promotion.setRuleType(PromotionRuleType.MIN_CART_AMOUNT);
        promotion.setRuleValue(BigDecimal.ZERO);
        promotion.setActionType(action);
        promotion.setActionValue(new BigDecimal(value));
        promotion.setTargetType(targetType);
        promotion.setTargetId(targetId);

        return promotionRepository.saveAndFlush(promotion);
    }
}