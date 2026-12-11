package com.example.shopapi.promotion.calculation;

import com.example.shopapi.cart.entities.Cart;
import com.example.shopapi.cart.entities.CartItem;
import com.example.shopapi.product.services.ProductPricingService;
import com.example.shopapi.promotion.engine.AppliedPromotion;
import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.services.CartItemFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PromotionDiscountAllocator {

    private final ProductPricingService pricingService;
    private final CartItemFinder cartItemFinder;

    public Map<Long, BigDecimal> allocate(
            Cart cart,
            CartPriceResult priceResult
    ) {
        Map<Long, BigDecimal> result = new HashMap<>();

        for (AppliedPromotion applied : priceResult.appliedPromotions()) {
            BigDecimal discount = applied.result().discountAmount();

            if (discount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            Promotion promotion = applied.promotion();

            List<CartItem> items = cartItemFinder.findItems(
                    cart,
                    promotion.getTargetType(),
                    promotion.getTargetId()
            );

            BigDecimal subtotal = items.stream()
                    .map(this::lineTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (subtotal.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            for (CartItem item : items) {
                BigDecimal share = lineTotal(item)
                        .divide(subtotal, 4, RoundingMode.HALF_UP);

                result.merge(
                        item.getVariant().getId(),
                        discount.multiply(share),
                        BigDecimal::add
                );
            }
        }

        return result;
    }

    private BigDecimal lineTotal(CartItem item) {
        return pricingService
                .calculateEffectivePrice(item.getVariant())
                .multiply(BigDecimal.valueOf(item.getQuantity()));
    }
}