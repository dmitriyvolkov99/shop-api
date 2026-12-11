package com.example.shopapi.promotion.calculation;

import com.example.shopapi.product.services.ProductPricingService;
import com.example.shopapi.promotion.engine.PromotionContext;
import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.enums.PromotionTargetType;
import com.example.shopapi.promotion.services.CartItemFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class TargetSubtotalCalculator {

    private final CartItemFinder cartItemFinder;
    private final ProductPricingService pricingService;

    public BigDecimal calculate(
            Promotion promotion,
            PromotionContext context
    ) {
        if (promotion.getTargetType() == PromotionTargetType.ALL) {
            return context.getCartTotal();
        }

        return cartItemFinder.findItems(
                        context.getCart(),
                        promotion.getTargetType(),
                        promotion.getTargetId()
                )
                .stream()
                .map(item ->
                        pricingService.calculateEffectivePrice(item.getVariant())
                                .multiply(BigDecimal.valueOf(item.getQuantity()))
                )
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}