package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.model.OrderMessage;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;

public final class OrderGenerationLoop {
    private final OrderFactory orderFactory;
    private final Duration interval;
    private final Consumer<OrderMessage> orderHandler;

    public OrderGenerationLoop(OrderFactory orderFactory, Duration interval, Consumer<OrderMessage> orderHandler) {
        this.orderFactory = Objects.requireNonNull(orderFactory);
        this.interval = Objects.requireNonNull(interval);
        this.orderHandler = Objects.requireNonNull(orderHandler);
        if (interval.isZero() || interval.isNegative()) {
            throw new IllegalArgumentException("Generation interval must be positive");
        }
    }

    public void run() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            orderHandler.accept(orderFactory.create());
            Thread.sleep(interval);
        }
    }
}
