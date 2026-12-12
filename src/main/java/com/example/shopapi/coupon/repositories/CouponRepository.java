package com.example.shopapi.coupon.repositories;

import com.example.shopapi.coupon.entities.Coupon;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CouponRepository
        extends JpaRepository<Coupon, Long> {

    Optional<Coupon> findByCodeIgnoreCase(
            String code
    );

    boolean existsByCodeIgnoreCase(
            String code
    );

    @Modifying
    @Query("""
    update Coupon c
       set c.usedCount = c.usedCount + 1
     where c.id = :id
       and (c.usageLimit is null or c.usedCount < c.usageLimit)
""")
    int tryIncreaseUsage(@Param("id") Long id);

    @Modifying
    @Query("""
    update Coupon c
       set c.usedCount = c.usedCount - 1
     where c.id = :id
       and c.usedCount > 0
""")
    int decreaseUsage(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Coupon c where lower(c.code) = lower(:code)")
    Optional<Coupon> findByCodeForUpdate(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Coupon c where c.id = :id")
    Optional<Coupon> findByIdForUpdate(@Param("id") Long id);
}