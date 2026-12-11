package com.example.shopapi.common.exception.notFound;

public class ReturnNotFoundException extends NotFoundException {

    public ReturnNotFoundException(Long id) {
        super("Return not found with id: " + id);
    }

}