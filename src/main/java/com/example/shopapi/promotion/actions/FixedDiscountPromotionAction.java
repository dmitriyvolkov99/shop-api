package com.example.shopapi.promotion.actions;

import com.example.shopapi.promotion.calculation.TargetSubtotalCalculator;
import com.example.shopapi.promotion.engine.PromotionContext;
import com.example.shopapi.promotion.engine.PromotionResult;
import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.enums.PromotionActionType;
import com.example.shopapi.promotion.interfaces.PromotionAction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
public class FixedDiscountPromotionAction implements PromotionAction {

    private final TargetSubtotalCalculator subtotalCalculator;
    @Override
    public PromotionActionType getType() {
        return PromotionActionType.FIXED_DISCOUNT;
    }

    @Override
    public PromotionResult apply(
            Promotion promotion,
            PromotionContext context
    )
    {
        return PromotionResult.fixedDiscount(
                promotion.getActionValue().min(
                        subtotalCalculator.calculate(promotion, context)
                )
        );
    }
}