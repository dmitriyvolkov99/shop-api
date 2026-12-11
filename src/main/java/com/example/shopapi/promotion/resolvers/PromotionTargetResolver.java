package com.example.shopapi.promotion.resolvers;

import com.example.shopapi.promotion.engine.PromotionContext;
import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.enums.PromotionTargetType;
import com.example.shopapi.promotion.services.CartItemFinder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class PromotionTargetResolver {

    private final CartItemFinder cartItemFinder;

    public boolean matches(
            Promotion promotion,
            PromotionContext context
    ) {
        PromotionTargetType type = promotion.getTargetType();

        if (type == PromotionTargetType.ALL
                || type == PromotionTargetType.SAME_PRODUCT) {
            return true;
        }

        if (context.getCart() == null) {
            return false;
        }

        return !cartItemFinder.findItems(
                context.getCart(),
                type,
                promotion.getTargetId()
        ).isEmpty();
    }
}