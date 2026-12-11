package com.example.shopapi.common.exception.runtime;

public abstract class ApiException extends RuntimeException {

    protected ApiException(String message) {
        super(message);
    }
}