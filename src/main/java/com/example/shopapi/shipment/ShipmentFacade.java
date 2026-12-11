package com.example.shopapi.shipment;

import com.example.shopapi.common.exception.business.ShipmentStatusException;
import com.example.shopapi.order.enums.CustomerOrderStatus;
import com.example.shopapi.shipment.dto.ShipRequest;
import com.example.shopapi.shipment.dto.ShipmentResponse;
import com.example.shopapi.user.entities.User;
import com.example.shopapi.order.services.OrderWorkflowService;
import com.example.shopapi.auth.services.AuthorizationService;
import com.example.shopapi.auth.services.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ShipmentFacade {
    private final ShipmentService shipmentService;
    private final ShipmentMapper shipmentMapper;
    private final AuthorizationService authorizationService;
    private final CurrentUserService currentUserService;
    private final OrderWorkflowService orderWorkflowService;

    @Transactional(readOnly = true)
    public ShipmentResponse get(Long id){
        if(authorizationService.isAdmin()){
            return shipmentMapper.toResponse(
                    shipmentService.getById(id)
            );
        }

        User user = currentUserService.getCurrentUserEntity();

        return shipmentMapper.toResponse(
                shipmentService.getForUser(
                        id,
                        user.getId()
                )
        );
    }

    public void process(
            Long id
    ){
        Shipment shipment = shipmentService.getById(id);

        if (shipment.getOrder().getStatus() != CustomerOrderStatus.PAID) {
            throw new ShipmentStatusException(
                    "Order must be paid before shipment processing"
            );
        }

        shipmentService.process(shipment);
    }

    public void ship(
            Long id,
            ShipRequest request
    ){
        Shipment shipment = shipmentService.getById(id);

        orderWorkflowService.ship(
                shipment.getOrder(),
                request.carrier(),
                request.trackingNumber()
        );

        log.info("Order is shipped");
    }

    public void deliver(
            Long id
    ){
        Shipment shipment = shipmentService.getById(id);

        orderWorkflowService.deliver(
                shipment.getOrder()
        );

        log.info("Order is delivered");
    }

}