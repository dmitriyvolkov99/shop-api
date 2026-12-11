package com.example.shopapi.common.exception.conflict;

public class WishlistItemAlreadyExistsException extends ConflictException {

    public WishlistItemAlreadyExistsException(
            Long productId
    ) {
        super("Product with id " + productId + " is already in wishlist");
    }
}