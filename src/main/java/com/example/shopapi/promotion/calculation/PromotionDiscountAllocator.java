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
            Promotion promotion = applied.promotion();

            List<CartItem> items = cartItemFinder.findItems(
                    cart,
                    promotion.getTargetType(),
                    promotion.getTargetId()
            );

            List<BigDecimal> totals = items.stream()
                    .map(this::lineTotal)
                    .toList();

            BigDecimal subtotal = totals.stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (subtotal.signum() <= 0) {
                continue;
            }

            // скидка не может превышать сумму подходящих позиций
            BigDecimal discount = applied.result()
                    .discountAmount()
                    .min(subtotal);

            if (discount.signum() <= 0) {
                continue;
            }

            List<BigDecimal> shares = MoneySplitter.split(discount, totals);

            for (int i = 0; i < items.size(); i++) {
                result.merge(
                        items.get(i).getVariant().getId(),
                        shares.get(i),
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