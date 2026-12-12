package com.example.shopapi.product;

import com.example.shopapi.product.cache.ProductCacheKeyGenerator;
import com.example.shopapi.product.enums.ProductSort;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProductCacheKeyGeneratorTest {

    private final ProductCacheKeyGenerator generator = new ProductCacheKeyGenerator();
    private final PageRequest page = PageRequest.of(0, 20);

    @Test
    void should_differ_when_any_filter_differs() {
        String base = generator.generate(new ProductFilter(), page);

        assertThat(withFilter(f -> f.setSort(ProductSort.PRICE_ASC))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setBrand("Nike"))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setSku("A1"))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setMinRating(BigDecimal.valueOf(4)))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setInStock(true))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setDiscounted(true))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setUserId(5L))).isNotEqualTo(base);
        assertThat(withFilter(f -> f.setAttributes(Map.of("color", List.of("red")))))
                .isNotEqualTo(base);
    }

    @Test
    void should_be_stable_for_same_filter() {
        assertThat(generator.generate(new ProductFilter(), page))
                .isEqualTo(generator.generate(new ProductFilter(), page));
    }

    private String withFilter(java.util.function.Consumer<ProductFilter> c) {
        ProductFilter f = new ProductFilter();
        c.accept(f);
        return generator.generate(f, page);
    }
}