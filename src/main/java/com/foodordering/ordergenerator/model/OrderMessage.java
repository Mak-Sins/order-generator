package com.foodordering.ordergenerator.model;

import java.util.List;
import java.util.UUID;

public record OrderMessage(
        int schemaVersion,
        UUID orderId,
        OrderType orderType,
        String submittedAt,
        List<OrderItem> items) {

    public OrderMessage {
        items = List.copyOf(items);
    }
}
