package com.example.shopapi.product.services;

import com.example.shopapi.auth.services.AuthorizationService;
import com.example.shopapi.common.exception.notFound.ProductNotFoundException;
import com.example.shopapi.product.entities.Product;
import com.example.shopapi.product.enums.ProductStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductVisibilityService {

    private final AuthorizationService authorizationService;

    public void requireVisible(Product product) {
        if (product.getStatus() != ProductStatus.INACTIVE) {
            return;
        }

        if (authorizationService.isAuthenticated() && authorizationService.isAdmin()) {
            return;
        }

        throw new ProductNotFoundException(product.getId());
    }
}