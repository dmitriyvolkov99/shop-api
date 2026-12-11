package com.example.shopapi.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InventoryReservationRepository
        extends JpaRepository<InventoryReservation, Long> {


    List<InventoryReservation>
    findByOrderId(Long orderId);


    List<InventoryReservation>
    findByStatusAndExpiresAtBefore(
            InventoryReservationStatus status,
            LocalDateTime time
    );

    @Query("select r.id from InventoryReservation r where r.status = :status and r.expiresAt < :time")
    List<Long> findIdsByStatusAndExpiresAtBefore(
            @Param("status") InventoryReservationStatus status,
            @Param("time") LocalDateTime time
    );
}