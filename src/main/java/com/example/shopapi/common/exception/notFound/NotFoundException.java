package com.example.shopapi.common.exception.notFound;

import com.example.shopapi.common.exception.runtime.ApiException;

public abstract class NotFoundException extends ApiException {

    protected NotFoundException(String message) {
        super(message);
    }
}