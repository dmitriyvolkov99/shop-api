package com.example.shopapi.common.exception.business;

import com.example.shopapi.common.exception.runtime.ApiException;

public class BusinessException extends ApiException {

    public BusinessException(String message) {
        super(message);
    }
}