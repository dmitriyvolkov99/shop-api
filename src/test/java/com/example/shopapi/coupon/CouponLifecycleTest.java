package com.example.shopapi.coupon;

import com.example.shopapi.coupon.dto.CreateCouponRequest;
import com.example.shopapi.coupon.dto.UpdateCouponRequest;
import com.example.shopapi.coupon.entities.Coupon;
import com.example.shopapi.coupon.entities.CouponUsage;
import com.example.shopapi.coupon.repositories.CouponRepository;
import com.example.shopapi.coupon.repositories.CouponUsageRepository;
import com.example.shopapi.coupon.services.CouponUsageService;
import com.example.shopapi.discounts.enums.DiscountStatus;
import com.example.shopapi.discounts.enums.DiscountType;
import com.example.shopapi.order.entities.CustomerOrder;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CouponLifecycleTest {

    private final CouponMapperImpl mapper = new CouponMapperImpl();

    @Test
    void should_round_percent_discount_to_cents() {
        Coupon coupon = new Coupon();
        coupon.setType(DiscountType.PERCENT);
        coupon.setDiscountValue(BigDecimal.valueOf(15));

        assertThat(coupon.calculateDiscount(new BigDecimal("99.99")))
                .isEqualByComparingTo("15.00");
    }

    @Test
    void should_not_decrease_usage_below_zero() {
        Coupon coupon = new Coupon();

        coupon.decreaseUsage();

        assertThat(coupon.getUsedCount()).isZero();
    }

    @Test
    void should_release_usage_and_delete_record() {
        CouponUsageRepository usageRepository = mock(CouponUsageRepository.class);
        CouponRepository couponRepository = mock(CouponRepository.class);
        CouponUsageService service = new CouponUsageService(usageRepository, couponRepository);

        Coupon coupon = new Coupon();
        coupon.setId(5L);
        coupon.setUsedCount(1);

        CouponUsage usage = new CouponUsage();
        usage.setCoupon(coupon);

        CustomerOrder order = mock(CustomerOrder.class);
        when(order.getId()).thenReturn(10L);
        when(usageRepository.findByOrderId(10L)).thenReturn(Optional.of(usage));
        when(couponRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(coupon));

        service.releaseIfPresent(order);

        assertThat(coupon.getUsedCount()).isZero();
        verify(usageRepository).delete(usage);
    }

    @Test
    void should_use_defaults_when_create_request_has_nulls() {
        CreateCouponRequest request = new CreateCouponRequest(
                "SALE", DiscountType.FIXED_AMOUNT, BigDecimal.TEN, null,
                LocalDateTime.now(), LocalDateTime.now().plusDays(1),
                null, null, null, null, null, null
        );

        Coupon coupon = mapper.toEntity(request);

        assertThat(coupon.getPriority()).isZero();
        assertThat(coupon.getStackable()).isFalse();
        assertThat(coupon.getStatus()).isEqualTo(DiscountStatus.ACTIVE);
    }

    @Test
    void should_keep_values_when_update_request_has_nulls() {
        Coupon coupon = new Coupon();
        coupon.setPriority(7);
        coupon.setStackable(true);
        coupon.setStatus(DiscountStatus.ACTIVE);

        UpdateCouponRequest request = new UpdateCouponRequest(
                "SALE", DiscountType.FIXED_AMOUNT, BigDecimal.TEN, null,
                LocalDateTime.now(), LocalDateTime.now().plusDays(1),
                null, null, null, null, null, null, null
        );

        mapper.updateEntity(request, coupon);

        assertThat(coupon.getPriority()).isEqualTo(7);
        assertThat(coupon.getStackable()).isTrue();
        assertThat(coupon.getStatus()).isEqualTo(DiscountStatus.ACTIVE);
    }
}