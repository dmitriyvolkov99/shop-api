package com.example.shopapi.common.exception.notFound;

public class CartItemNotFoundException extends NotFoundException {

    public CartItemNotFoundException(Long id) {
        super("Cart item %d not found"
                .formatted(id));
    }
}