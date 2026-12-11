package com.example.shopapi.common.exception.conflict;

public class DuplicateSkuException extends ConflictException {

    public DuplicateSkuException(String sku) {
        super("SKU already exists: " + sku);
    }
}