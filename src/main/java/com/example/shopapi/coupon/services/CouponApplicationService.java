package com.example.shopapi.coupon.services;

import com.example.shopapi.common.infrastructure.redis.ratelimit.RedisRateLimitService;
import com.example.shopapi.coupon.dto.CouponApplicationRequest;
import com.example.shopapi.coupon.dto.CouponApplicationResult;
import com.example.shopapi.coupon.entities.Coupon;
import com.example.shopapi.common.exception.runtime.BadRequestException;
import com.example.shopapi.coupon.repositories.CouponUsageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class CouponApplicationService {

    private final CouponService couponService;
    private final CouponUsageRepository usageRepository;
    private final RedisRateLimitService rateLimitService;


    public CouponApplicationResult apply(
            CouponApplicationRequest request
    ) {
        if (!rateLimitService.tryConsume(
                "ratelimit:coupon:" + request.user().getId(),
                10,
                Duration.ofMinutes(1)
        )) {
            throw new BadRequestException("Too many coupon attempts, try again later");
        }

        Coupon coupon =
                couponService.getByCodeForUpdate(
                        request.code()
                );

        validate(coupon, request);

        BigDecimal discount =
                coupon.calculateDiscount(
                        request.orderTotal()
                );

        BigDecimal finalTotal =
                request.orderTotal()
                        .subtract(discount);

        return new CouponApplicationResult(
                coupon,
                discount,
                finalTotal
        );
    }

    private void validate(
            Coupon coupon,
            CouponApplicationRequest request
    ) {
        LocalDateTime now =
                LocalDateTime.now();

        if (!coupon.isApplicable(now)) {
            throw new BadRequestException("Invalid coupon");
        }

        if (!coupon.satisfiesMinimumOrder(request.orderTotal())) {
            throw new BadRequestException("Minimum order amount not reached");
        }

        if (!coupon.canBeUsed()) {
            throw new BadRequestException("Coupon usage limit exceeded");
        }

        long userUsages =
                usageRepository
                        .countByCouponIdAndUserId(
                                coupon.getId(),
                                request.user().getId()
                        );

        if (!coupon.canBeUsedByUser(userUsages)) {
            throw new BadRequestException("User coupon limit exceeded");
        }
    }
}