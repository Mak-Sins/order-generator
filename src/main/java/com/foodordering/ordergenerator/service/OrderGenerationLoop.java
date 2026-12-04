package com.foodordering.ordergenerator.service;

import java.time.Duration;
import java.util.Objects;

public final class OrderGenerationLoop {
    private final OrderFactory orderFactory;
    private final Duration interval;
    private final OrderHandler orderHandler;

    public OrderGenerationLoop(OrderFactory orderFactory, Duration interval, OrderHandler orderHandler) {
        this.orderFactory = Objects.requireNonNull(orderFactory);
        this.interval = Objects.requireNonNull(interval);
        this.orderHandler = Objects.requireNonNull(orderHandler);
        if (interval.isZero() || interval.isNegative()) {
            throw new IllegalArgumentException("Generation interval must be positive");
        }
    }

    public void run() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            orderHandler.handle(orderFactory.create());
            Thread.sleep(interval);
        }
    }
}
