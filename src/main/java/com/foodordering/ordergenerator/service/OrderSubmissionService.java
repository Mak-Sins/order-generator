package com.foodordering.ordergenerator.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.metrics.OrderGeneratorMetrics;
import com.foodordering.ordergenerator.metrics.OrderGeneratorMetrics.PublishOutcome;
import com.foodordering.ordergenerator.model.OrderMessage;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;

public final class OrderSubmissionService {
    private final OrderMessagePublisher publisher;
    private final ObjectMapper objectMapper;
    private final Duration initialRetryDelay;
    private final Duration maximumRetryDelay;
    private final Sleeper sleeper;
    private final Consumer<String> submittedMessage;
    private final Consumer<String> failureMessage;
    private final OrderGeneratorMetrics metrics;

    public OrderSubmissionService(
            OrderMessagePublisher publisher,
            ObjectMapper objectMapper,
            Duration initialRetryDelay,
            Duration maximumRetryDelay) {
        this(publisher, objectMapper, initialRetryDelay, maximumRetryDelay, new OrderGeneratorMetrics());
    }

    public OrderSubmissionService(
            OrderMessagePublisher publisher,
            ObjectMapper objectMapper,
            Duration initialRetryDelay,
            Duration maximumRetryDelay,
            OrderGeneratorMetrics metrics) {
        this(
                publisher,
                objectMapper,
                initialRetryDelay,
                maximumRetryDelay,
                Thread::sleep,
                System.out::println,
                System.err::println,
                metrics);
    }

    OrderSubmissionService(
            OrderMessagePublisher publisher,
            ObjectMapper objectMapper,
            Duration initialRetryDelay,
            Duration maximumRetryDelay,
            Sleeper sleeper,
            Consumer<String> submittedMessage,
            Consumer<String> failureMessage) {
        this(
                publisher,
                objectMapper,
                initialRetryDelay,
                maximumRetryDelay,
                sleeper,
                submittedMessage,
                failureMessage,
                new OrderGeneratorMetrics());
    }

    OrderSubmissionService(
            OrderMessagePublisher publisher,
            ObjectMapper objectMapper,
            Duration initialRetryDelay,
            Duration maximumRetryDelay,
            Sleeper sleeper,
            Consumer<String> submittedMessage,
            Consumer<String> failureMessage,
            OrderGeneratorMetrics metrics) {
        this.publisher = Objects.requireNonNull(publisher);
        this.objectMapper = Objects.requireNonNull(objectMapper);
        this.initialRetryDelay = requirePositive(initialRetryDelay, "Initial retry delay");
        this.maximumRetryDelay = requirePositive(maximumRetryDelay, "Maximum retry delay");
        if (maximumRetryDelay.compareTo(initialRetryDelay) < 0) {
            throw new IllegalArgumentException("Maximum retry delay must not be less than initial retry delay");
        }
        this.sleeper = Objects.requireNonNull(sleeper);
        this.submittedMessage = Objects.requireNonNull(submittedMessage);
        this.failureMessage = Objects.requireNonNull(failureMessage);
        this.metrics = Objects.requireNonNull(metrics);
    }

    public void submit(OrderMessage order) throws InterruptedException {
        byte[] body = serialize(order);
        long retryDelayMillis = initialRetryDelay.toMillis();

        while (!Thread.currentThread().isInterrupted()) {
            metrics.recordPublishAttempt();
            long publishStartedAt = System.nanoTime();
            PublishResult result;
            try {
                result = publisher.publish(body);
            } catch (InterruptedException exception) {
                metrics.recordPublishOutcome(PublishOutcome.INTERRUPTED);
                throw exception;
            } catch (RuntimeException exception) {
                metrics.recordPublishOutcome(PublishOutcome.ERROR);
                throw exception;
            } finally {
                metrics.observePublishDuration(System.nanoTime() - publishStartedAt);
            }

            if (result.isAcceptedAndRoutable()) {
                metrics.recordPublishOutcome(PublishOutcome.ACCEPTED);
                metrics.recordSuccessfulPublish();
                submittedMessage.accept("Order Submitted: " + order.orderId());
                return;
            }

            metrics.recordPublishOutcome(result.returned() ? PublishOutcome.RETURNED : PublishOutcome.FAILED);
            metrics.recordRetry();
            failureMessage.accept(
                    "Order publish failed for " + order.orderId() + ": " + result.failureReason()
                            + "; retrying in " + retryDelayMillis + " ms");
            sleeper.sleep(retryDelayMillis);
            long maximumDelayMillis = maximumRetryDelay.toMillis();
            retryDelayMillis = retryDelayMillis >= maximumDelayMillis / 2
                    ? maximumDelayMillis
                    : Math.min(maximumDelayMillis, retryDelayMillis * 2);
        }
        throw new InterruptedException("Order submission interrupted before broker acceptance");
    }

    private byte[] serialize(OrderMessage order) {
        try {
            return objectMapper.writeValueAsBytes(order);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize generated order " + order.orderId(), exception);
        }
    }

    private static Duration requirePositive(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isZero() || value.isNegative() || value.toMillis() < 1) {
            throw new IllegalArgumentException(name + " must be at least one millisecond");
        }
        return value;
    }

    @FunctionalInterface
    interface Sleeper {
        void sleep(long milliseconds) throws InterruptedException;
    }
}
