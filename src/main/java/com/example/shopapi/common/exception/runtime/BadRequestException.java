package com.example.shopapi.common.exception.runtime;

public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(message);
    }
}