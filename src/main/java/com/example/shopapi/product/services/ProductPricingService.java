package com.example.shopapi.product.services;

import com.example.shopapi.discounts.services.DiscountStackingService;
import com.example.shopapi.productVariant.entities.ProductVariant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class ProductPricingService {

    private final DiscountStackingService discountStackingService;
    private final ProductBasePriceService basePriceService;

    public BigDecimal getBasePrice(
            ProductVariant variant
    ) {
        return basePriceService.getBasePrice(variant);
    }

    public BigDecimal calculateSubtotal(
            BigDecimal unitPrice,
            int quantity
    ) {
        return unitPrice.multiply(
                BigDecimal.valueOf(quantity)
        );
    }

    public BigDecimal calculateEffectivePrice(
            ProductVariant variant
    ) {
        return discountStackingService.calculate(
                variant,
                getBasePrice(variant)
        );
    }

}