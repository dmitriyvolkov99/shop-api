package com.example.shopapi.common.exception.conflict;

import com.example.shopapi.common.exception.runtime.ApiException;

public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(message);
    }
}