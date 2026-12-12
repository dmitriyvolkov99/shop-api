package com.example.shopapi.product;

import com.example.shopapi.auth.services.AuthorizationService;
import com.example.shopapi.common.exception.notFound.ProductNotFoundException;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.enums.ProductStatus;
import com.example.shopapi.product.services.ProductVisibilityService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductVisibilityServiceTest {

    private final AuthorizationService authorization = mock(AuthorizationService.class);
    private final ProductVisibilityService service = new ProductVisibilityService(authorization);

    @Test
    void should_allow_anyone_to_see_active_product() {
        assertThatCode(() -> service.requireVisible(product(ProductStatus.ACTIVE)))
                .doesNotThrowAnyException();
    }

    @Test
    void should_hide_inactive_product_from_anonymous_and_regular_users() {
        when(authorization.isAuthenticated()).thenReturn(false);

        assertThatThrownBy(() -> service.requireVisible(product(ProductStatus.INACTIVE)))
                .isInstanceOf(ProductNotFoundException.class);

        when(authorization.isAuthenticated()).thenReturn(true);
        when(authorization.isAdmin()).thenReturn(false);

        assertThatThrownBy(() -> service.requireVisible(product(ProductStatus.INACTIVE)))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void should_show_inactive_product_to_admin() {
        when(authorization.isAuthenticated()).thenReturn(true);
        when(authorization.isAdmin()).thenReturn(true);

        assertThatCode(() -> service.requireVisible(product(ProductStatus.INACTIVE)))
                .doesNotThrowAnyException();
    }

    private Product product(ProductStatus status) {
        Product product = new Product();
        product.setId(1L);
        product.setStatus(status);
        return product;
    }
}