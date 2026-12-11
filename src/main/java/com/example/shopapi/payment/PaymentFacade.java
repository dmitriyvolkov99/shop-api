package com.example.shopapi.payment;

import com.example.shopapi.common.exception.business.PaymentStatusException;
import com.example.shopapi.order.enums.OrderCancellationReason;
import com.example.shopapi.order.services.OrderCancellationService;
import com.example.shopapi.order.services.OrderWorkflowService;
import com.example.shopapi.auth.services.AuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentFacade {

    private final PaymentService paymentService;
    private final OrderWorkflowService orderWorkflowService;
    private final AuthorizationService authorizationService;
    private final OrderCancellationService orderCancellationService;

    @Transactional
    public void pay(
            Long orderId
    ) {
        Payment payment = paymentService.getEntity(orderId);
        authorizationService.requireOrderAccess(
                payment.getOrder()
        );
        orderWorkflowService.pay(payment.getOrder());
        log.info("Order is paid");
    }

    @Transactional
    public void refund(
            Long orderId
    ) {
        authorizationService.requireAdmin();
        Payment payment = paymentService.getEntity(orderId);
        if (!payment.getStatus().canRefund()) {
            throw new PaymentStatusException("Only paid orders can be refunded");
        }
        orderCancellationService.cancel(
                payment.getOrder(),
                OrderCancellationReason.ADMIN_ACTION
        );
        log.info("Order is refunded and cancelled");
    }

}