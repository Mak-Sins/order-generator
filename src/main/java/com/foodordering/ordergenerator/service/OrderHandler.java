package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.model.OrderMessage;

@FunctionalInterface
public interface OrderHandler {
    void handle(OrderMessage order) throws InterruptedException;
}
