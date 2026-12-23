package com.foodordering.ordergenerator.service;

import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public final class OrderGenerationLoop {
    private static final Set<Integer> SUPPORTED_MULTIPLIERS = Set.of(1, 5, 10, 20, 30, 40, 50);

    private final OrderFactory orderFactory;
    private final Duration baseInterval;
    private final OrderHandler orderHandler;
    private final Object rateMonitor = new Object();
    private int multiplier = 1;

    public OrderGenerationLoop(OrderFactory orderFactory, Duration baseInterval, OrderHandler orderHandler) {
        this.orderFactory = Objects.requireNonNull(orderFactory);
        this.baseInterval = Objects.requireNonNull(baseInterval);
        this.orderHandler = Objects.requireNonNull(orderHandler);
        if (baseInterval.isZero() || baseInterval.isNegative()) {
            throw new IllegalArgumentException("Generation interval must be positive");
        }
    }

    public void setMultiplier(int multiplier) {
        if (!SUPPORTED_MULTIPLIERS.contains(multiplier)) {
            throw new IllegalArgumentException("Generation multiplier must be one of 1, 5, 10, 20, 30, 40, or 50");
        }

        synchronized (rateMonitor) {
            this.multiplier = multiplier;
            rateMonitor.notifyAll();
        }
    }

    public int multiplier() {
        synchronized (rateMonitor) {
            return multiplier;
        }
    }

    public Duration currentInterval() {
        synchronized (rateMonitor) {
            return baseInterval.dividedBy(multiplier);
        }
    }

    public void run() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            orderHandler.handle(orderFactory.create());
            awaitNextInterval();
        }
    }

    private void awaitNextInterval() throws InterruptedException {
        long waitStartedAt = System.nanoTime();
        synchronized (rateMonitor) {
            while (true) {
                long intervalNanos = toNanosSaturated(baseInterval.dividedBy(multiplier));
                long elapsedNanos = System.nanoTime() - waitStartedAt;
                long remainingNanos = intervalNanos - elapsedNanos;
                if (remainingNanos <= 0) {
                    return;
                }
                TimeUnit.NANOSECONDS.timedWait(rateMonitor, remainingNanos);
            }
        }
    }

    private static long toNanosSaturated(Duration duration) {
        try {
            return duration.toNanos();
        } catch (ArithmeticException exception) {
            return Long.MAX_VALUE;
        }
    }
}
