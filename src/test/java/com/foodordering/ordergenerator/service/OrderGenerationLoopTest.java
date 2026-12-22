package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.model.OrderMessage;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderGenerationLoopTest {
    @Test
    void startsAtOneTimesAndMapsSupportedMultipliersToNominalIntervals() {
        OrderGenerationLoop loop = new OrderGenerationLoop(
                new OrderFactory(),
                Duration.ofSeconds(5),
                order -> {
                });

        assertEquals(1, loop.multiplier());
        assertEquals(Duration.ofSeconds(5), loop.currentInterval());

        loop.setMultiplier(5);
        assertEquals(Duration.ofSeconds(1), loop.currentInterval());
        loop.setMultiplier(10);
        assertEquals(Duration.ofMillis(500), loop.currentInterval());
        loop.setMultiplier(50);
        assertEquals(Duration.ofMillis(100), loop.currentInterval());
        loop.setMultiplier(1);
        assertEquals(Duration.ofSeconds(5), loop.currentInterval());
        assertThrows(IllegalArgumentException.class, () -> loop.setMultiplier(2));
    }

    @Test
    void emitsOrdersPeriodicallyUntilInterrupted() throws InterruptedException {
        CountDownLatch generatedOrders = new CountDownLatch(3);
        AtomicInteger generatedCount = new AtomicInteger();
        OrderGenerationLoop loop = new OrderGenerationLoop(
                new OrderFactory(),
                Duration.ofMillis(20),
                (OrderMessage order) -> {
                    generatedCount.incrementAndGet();
                    generatedOrders.countDown();
                });
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            executor.submit(() -> {
                try {
                    loop.run();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });

            assertTrue(generatedOrders.await(2, TimeUnit.SECONDS));
            assertTrue(generatedCount.get() >= 3);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void recalculatesAnActiveWaitWhenMultiplierChanges() throws InterruptedException {
        CountDownLatch firstOrderHandled = new CountDownLatch(1);
        CountDownLatch secondOrderHandled = new CountDownLatch(1);
        AtomicInteger handledOrders = new AtomicInteger();
        OrderGenerationLoop loop = new OrderGenerationLoop(
                new OrderFactory(),
                Duration.ofSeconds(5),
                order -> {
                    if (handledOrders.incrementAndGet() == 1) {
                        firstOrderHandled.countDown();
                    } else {
                        secondOrderHandled.countDown();
                    }
                });
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            executor.submit(() -> {
                try {
                    loop.run();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });

            assertTrue(firstOrderHandled.await(2, TimeUnit.SECONDS));
            Thread.sleep(50);
            loop.setMultiplier(50);
            assertTrue(secondOrderHandled.await(2, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void doesNotGenerateAnotherOrderWhileCurrentOrderHandlerIsWaiting() throws InterruptedException {
        CountDownLatch firstOrderHandling = new CountDownLatch(1);
        CountDownLatch finishFirstOrder = new CountDownLatch(1);
        CountDownLatch secondOrderHandling = new CountDownLatch(1);
        AtomicInteger handledOrders = new AtomicInteger();
        OrderGenerationLoop loop = new OrderGenerationLoop(
                new OrderFactory(),
                Duration.ofMillis(10),
                order -> {
                    if (handledOrders.incrementAndGet() == 1) {
                        firstOrderHandling.countDown();
                        finishFirstOrder.await();
                    } else {
                        secondOrderHandling.countDown();
                    }
                });
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            executor.submit(() -> {
                try {
                    loop.run();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });

            assertTrue(firstOrderHandling.await(2, TimeUnit.SECONDS));
            Thread.sleep(50);
            assertTrue(handledOrders.get() == 1);
            finishFirstOrder.countDown();
            assertTrue(secondOrderHandling.await(2, TimeUnit.SECONDS));
        } finally {
            finishFirstOrder.countDown();
            executor.shutdownNow();
        }
    }
}
