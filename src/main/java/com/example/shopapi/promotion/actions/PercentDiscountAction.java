package com.example.shopapi.promotion.actions;

import com.example.shopapi.promotion.calculation.TargetSubtotalCalculator;
import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.engine.PromotionContext;
import com.example.shopapi.promotion.engine.PromotionResult;
import com.example.shopapi.promotion.enums.PromotionActionType;
import com.example.shopapi.promotion.interfaces.PromotionAction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
@RequiredArgsConstructor
public class PercentDiscountAction implements PromotionAction {

    private final TargetSubtotalCalculator subtotalCalculator;

    @Override
    public PromotionActionType getType() {
        return PromotionActionType.PERCENT_DISCOUNT;
    }

    @Override
    public PromotionResult apply(
            Promotion promotion,
            PromotionContext context
    ) {
        BigDecimal targetTotal =
                subtotalCalculator.calculate(promotion, context);

        BigDecimal discount =
                targetTotal
                        .multiply(
                                promotion.getActionValue()
                        )
                        .divide(
                                BigDecimal.valueOf(100),
                                2,
                                RoundingMode.HALF_UP
                        );

        return PromotionResult.fixedDiscount(
                discount
        );
    }
}