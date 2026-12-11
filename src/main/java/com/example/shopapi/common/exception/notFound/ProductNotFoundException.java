package com.example.shopapi.common.exception.notFound;

public class ProductNotFoundException extends NotFoundException {

    public ProductNotFoundException(Long id) {
        super("Product not found with id: " + id);
    }

}