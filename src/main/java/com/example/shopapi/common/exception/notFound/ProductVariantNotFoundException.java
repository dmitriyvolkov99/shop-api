package com.example.shopapi.common.exception.notFound;

public class ProductVariantNotFoundException extends NotFoundException {

    public ProductVariantNotFoundException(Long id) {
        super("Variant not found: " + id);
    }

    public ProductVariantNotFoundException(String message) {
        super(message);
    }
}