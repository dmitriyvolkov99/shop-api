package com.example.shopapi.common.exception.business;

public class EmptyCartException extends BusinessException {

    public EmptyCartException() {
        super("Cart is empty");
    }
}