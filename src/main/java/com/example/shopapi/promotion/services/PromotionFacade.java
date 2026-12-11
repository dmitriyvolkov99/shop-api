package com.example.shopapi.promotion.services;

import com.example.shopapi.promotion.entities.Promotion;
import com.example.shopapi.promotion.PromotionMapper;
import com.example.shopapi.promotion.dto.CreatePromotionRequest;
import com.example.shopapi.promotion.dto.PromotionResponse;
import com.example.shopapi.promotion.dto.UpdatePromotionRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PromotionFacade {

    private final PromotionService promotionService;
    private final PromotionMapper promotionMapper;

    @Transactional(readOnly = true)
    public List<PromotionResponse> getPromotions() {
        return promotionService.getPromotions()
                .stream()
                .map(promotionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PromotionResponse getPromotion(
            Long id
    ) {
        return promotionMapper.toResponse(
                promotionService.getPromotion(id)
        );
    }

    public PromotionResponse create(
            CreatePromotionRequest request
    ) {
        log.info("Promotion is created");

        return promotionMapper.toResponse(
                promotionService.create(request)
        );
    }

    public PromotionResponse update(
            Long id,
            UpdatePromotionRequest request
    ) {
        Promotion promotion = promotionService.getPromotion(id);

        log.info("Promotion is updated");

        return promotionMapper.toResponse(
                promotionService.update(
                        promotion,
                        request
                )
        );
    }

    public void delete(
            Long id
    ) {
        promotionService.delete(
                promotionService.getPromotion(id)
        );

        log.info("Promotion is deleted");
    }

    public PromotionResponse publish(
            Long promotionId
    ) {
        Promotion promotion =
                promotionService.getPromotion(
                        promotionId
                );

        promotionService.publish(promotion);

        log.info("Promotion is published");

        return promotionMapper.toResponse(
                promotion
        );
    }

    public PromotionResponse pause(
            Long promotionId
    ) {
        Promotion promotion =
                promotionService.getPromotion(
                        promotionId
                );

        promotionService.pause(
                promotion
        );

        log.info("Promotion is paused");

        return promotionMapper.toResponse(
                promotion
        );
    }

    public PromotionResponse activate(
            Long promotionId
    ) {
        Promotion promotion =
                promotionService.getPromotion(
                        promotionId
                );

        promotionService.activate(promotion);

        log.info("Promotion is activated");

        return promotionMapper.toResponse(promotion);
    }
}
