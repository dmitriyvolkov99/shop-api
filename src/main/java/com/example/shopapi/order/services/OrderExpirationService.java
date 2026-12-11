package com.example.shopapi.order.services;

import com.example.shopapi.order.enums.CustomerOrderStatus;
import com.example.shopapi.order.enums.OrderCancellationReason;
import com.example.shopapi.order.repositories.CustomerOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderExpirationService {

    private final CustomerOrderRepository repository;
    private final OrderCancellationService cancellationService;
    private final TransactionTemplate transactionTemplate;

    public void cancelExpiredOrders() {
        List<Long> ids = repository.findExpiredPendingOrderIds(
                CustomerOrderStatus.PENDING,
                LocalDateTime.now()
        );
        for (Long id : ids) {
            try {
                transactionTemplate.executeWithoutResult(status -> cancelOne(id));
            } catch (Exception ex) {
                log.error("Failed to cancel expired order id={}", id, ex);
            }
        }
    }

    private void cancelOne(Long id) {
        repository.findWithDetailsById(id).ifPresent(order -> {
            if (order.getStatus() == CustomerOrderStatus.PENDING) {
                cancellationService.cancel(order, OrderCancellationReason.PAYMENT_TIMEOUT);
            }
        });
    }
}