package com.foodordering.ordergenerator.model;

import java.util.List;
import java.util.UUID;

public record OrderMessage(
        int schemaVersion,
        UUID orderId,
        OrderType orderType,
        String submittedAt,
        List<OrderItem> items,
        FulfillmentType fulfillmentType,
        DeliveryAddress deliveryAddress) {

    public OrderMessage {
        items = List.copyOf(items);
    }
}
