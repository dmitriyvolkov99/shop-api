package com.example.shopapi.common.exception.notFound;


public class ShipmentNotFoundException extends NotFoundException {

    public ShipmentNotFoundException(Long id) {
        super("Shipment not found with id: " + id);
    }

}