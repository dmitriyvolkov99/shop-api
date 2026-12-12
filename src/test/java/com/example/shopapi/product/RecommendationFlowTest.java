package com.example.shopapi.product;

import com.example.shopapi.brand.Brand;
import com.example.shopapi.brand.BrandRepository;
import com.example.shopapi.category.Category;
import com.example.shopapi.category.CategoryRepository;
import com.example.shopapi.common.exception.conflict.WishlistItemAlreadyExistsException;
import com.example.shopapi.common.exception.notFound.ProductNotFoundException;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.enums.ProductStatus;
import com.example.shopapi.product.repositories.ProductRepository;
import com.example.shopapi.product.services.RecommendationService;
import com.example.shopapi.searchHistory.SearchHistoryService;
import com.example.shopapi.testconfig.IntegrationTest;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.user.repositories.UserRepository;
import com.example.shopapi.wishlist.WishlistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationFlowTest extends IntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired private RecommendationService recommendationService;
    @Autowired private WishlistService wishlistService;
    @Autowired private SearchHistoryService searchHistoryService;
    @Autowired private UserRepository userRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;

    private User user;
    private Category catA;
    private Category catB;
    private Brand brandX;
    private Brand brandY;

    @BeforeEach
    void setUp() {
        int n = SEQ.incrementAndGet();

        user = new User();
        user.setUsername("rec_user_" + n);
        user.setEmail("rec_user_" + n + "@test.com");
        user.setPassword("password");
        user = userRepository.save(user);

        catA = category("Cat A " + n);
        catB = category("Cat B " + n);
        brandX = brand("Brand X " + n);
        brandY = brand("Brand Y " + n);
    }

    @Test
    void should_return_only_active_popular_products_when_profile_is_empty() {
        Product active = product("Active chair", catB, brandY, ProductStatus.ACTIVE);
        Product inactive = product("Hidden chair", catB, brandY, ProductStatus.INACTIVE);

        Page<Product> page = recommendationService.recommend(user, PageRequest.of(0, 10));

        assertThat(ids(page)).contains(active.getId());
        assertThat(ids(page)).doesNotContain(inactive.getId());
    }

    @Test
    void should_rank_by_score_and_exclude_wishlisted_and_inactive() {
        Product wished = product("Wished", catA, brandX, ProductStatus.ACTIVE);
        Product best = product("Same cat and brand", catA, brandX, ProductStatus.ACTIVE);
        Product sameCat = product("Same cat only", catA, brandY, ProductStatus.ACTIVE);
        Product sameBrand = product("Same brand only", catB, brandX, ProductStatus.ACTIVE);
        Product unrelated = product("Unrelated", catB, brandY, ProductStatus.ACTIVE);
        Product inactive = product("Inactive same", catA, brandX, ProductStatus.INACTIVE);

        wishlistService.add(user, wished.getId());

        Page<Product> page = recommendationService.recommend(user, PageRequest.of(0, 10));
        List<Long> ids = ids(page);

        assertThat(ids.get(0)).isEqualTo(best.getId());
        assertThat(ids).contains(sameCat.getId(), sameBrand.getId());
        assertThat(ids).doesNotContain(
                wished.getId(), unrelated.getId(), inactive.getId());
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    void should_recommend_by_search_history_only() {
        Product gadget = product("Super Gadget", catB, brandY, ProductStatus.ACTIVE);
        product("Plain chair", catB, brandY, ProductStatus.ACTIVE);

        searchHistoryService.save(user, "gadget");

        Page<Product> page = recommendationService.recommend(user, PageRequest.of(0, 10));

        assertThat(page.getContent()).isNotEmpty();
        assertThat(page.getContent().get(0).getId()).isEqualTo(gadget.getId());
    }

    @Test
    void should_keep_score_order_when_client_passes_sort() {
        Product wished = product("Wished", catA, brandX, ProductStatus.ACTIVE);
        Product best = product("ZZZ best", catA, brandX, ProductStatus.ACTIVE);
        product("AAA weaker", catA, brandY, ProductStatus.ACTIVE);

        wishlistService.add(user, wished.getId());

        Page<Product> page = recommendationService.recommend(
                user,
                PageRequest.of(0, 10, Sort.by("name"))
        );

        assertThat(page.getContent().get(0).getId()).isEqualTo(best.getId());
    }

    @Test
    void should_not_add_inactive_product_or_duplicate_to_wishlist() {
        Product inactive = product("Inactive", catA, brandX, ProductStatus.INACTIVE);
        Product active = product("Active", catA, brandX, ProductStatus.ACTIVE);

        assertThatThrownBy(() -> wishlistService.add(user, inactive.getId()))
                .isInstanceOf(ProductNotFoundException.class);

        wishlistService.add(user, active.getId());

        assertThat(wishlistService.contains(user, active.getId())).isTrue();
        assertThatThrownBy(() -> wishlistService.add(user, active.getId()))
                .isInstanceOf(WishlistItemAlreadyExistsException.class);
    }

    private List<Long> ids(Page<Product> page) {
        return page.getContent().stream().map(Product::getId).toList();
    }

    private Category category(String name) {
        Category c = new Category();
        c.setName(name);
        return categoryRepository.save(c);
    }

    private Brand brand(String name) {
        Brand b = new Brand();
        b.setName(name);
        return brandRepository.save(b);
    }

    private Product product(String name, Category category, Brand brand, ProductStatus status) {
        Product p = new Product();
        p.setName(name);
        p.setSku("SKU-" + SEQ.incrementAndGet());
        p.setBrand(brand);
        p.setCategory(category);
        p.setPrice(BigDecimal.TEN);
        p.setStockQuantity(10);
        p.setStatus(status);
        return productRepository.save(p);
    }
}