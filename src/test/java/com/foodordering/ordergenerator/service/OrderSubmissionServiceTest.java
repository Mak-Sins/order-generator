package com.foodordering.ordergenerator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.metrics.OrderGeneratorMetrics;
import com.foodordering.ordergenerator.model.OrderMessage;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderSubmissionServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void retriesTheSameSerializedOrderWithCappedBackoffAndReportsOnlySuccess() throws Exception {
        OrderMessage order = new OrderFactory().create();
        List<byte[]> publishedBodies = new ArrayList<>();
        List<Long> retryDelays = new ArrayList<>();
        List<String> submittedMessages = new ArrayList<>();
        List<String> failureMessages = new ArrayList<>();
        AtomicInteger attempt = new AtomicInteger();
        OrderGeneratorMetrics metrics = new OrderGeneratorMetrics();

        OrderMessagePublisher publisher = body -> {
            publishedBodies.add(body.clone());
            return switch (attempt.getAndIncrement()) {
                case 0 -> PublishResult.returned("no matching route");
                case 1 -> PublishResult.failed("confirm timed out");
                case 2 -> PublishResult.failed("broker unavailable");
                default -> PublishResult.accepted();
            };
        };
        OrderSubmissionService service = new OrderSubmissionService(
                publisher,
                objectMapper,
                Duration.ofSeconds(1),
                Duration.ofSeconds(2),
                retryDelays::add,
                submittedMessages::add,
                failureMessages::add,
                metrics);

        service.submit(order);

        assertEquals(4, publishedBodies.size());
        for (byte[] publishedBody : publishedBodies) {
            assertArrayEquals(publishedBodies.get(0), publishedBody);
        }
        JsonNode publishedOrder = objectMapper.readTree(publishedBodies.get(0));
        assertEquals(order.orderId().toString(), publishedOrder.path("orderId").asText());
        assertEquals(List.of(1_000L, 2_000L, 2_000L), retryDelays);
        assertEquals(3, failureMessages.size());
        assertEquals(List.of("Order Submitted: " + order.orderId()), submittedMessages);

        String metricsOutput = scrape(metrics);
        assertTrue(metricsOutput.contains("order_generator_published_orders_total 1.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_attempts_total 4.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_retries_total 3.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_outcomes_total{outcome=\"accepted\",} 1.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_outcomes_total{outcome=\"returned\",} 1.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_outcomes_total{outcome=\"failed\",} 2.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_duration_seconds_count 4.0"));
        assertTrue(metricsOutput.contains("order_generator_generation_multiplier 1.0"));
        assertTrue(metricValue(
                metricsOutput,
                "order_generator_last_successful_publish_timestamp_seconds") > 0);
        assertFalse(metricsOutput.contains(order.orderId().toString()));
    }

    @Test
    void failedAttemptsDoNotSetSuccessfulPublishMetrics() throws Exception {
        OrderGeneratorMetrics metrics = new OrderGeneratorMetrics();
        OrderSubmissionService service = new OrderSubmissionService(
                body -> PublishResult.failed("confirm timed out"),
                objectMapper,
                Duration.ofSeconds(1),
                Duration.ofSeconds(2),
                milliseconds -> {
                    throw new InterruptedException("stop after first retry decision");
                },
                message -> {
                },
                message -> {
                },
                metrics);

        assertThrows(InterruptedException.class, () -> service.submit(new OrderFactory().create()));

        String metricsOutput = scrape(metrics);
        assertTrue(metricsOutput.contains("order_generator_published_orders_total 0.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_attempts_total 1.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_retries_total 1.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_outcomes_total{outcome=\"failed\",} 1.0"));
        assertTrue(metricsOutput.contains("order_generator_publish_duration_seconds_count 1.0"));
        assertTrue(metricsOutput.contains("order_generator_last_successful_publish_timestamp_seconds 0.0"));
    }

    @Test
    void doesNotReportSubmissionForUnconfirmedOrReturnedOrders() {
        assertFalse(PublishResult.failed("confirm timed out").isAcceptedAndRoutable());
        assertFalse(PublishResult.returned("unroutable").isAcceptedAndRoutable());
        assertTrue(PublishResult.accepted().isAcceptedAndRoutable());
    }

    private String scrape(OrderGeneratorMetrics metrics) throws Exception {
        StringWriter output = new StringWriter();
        metrics.writePrometheusMetrics(output);
        return output.toString();
    }

    private double metricValue(String output, String metricName) {
        return output.lines()
                .filter(line -> line.startsWith(metricName + " "))
                .mapToDouble(line -> Double.parseDouble(line.substring(metricName.length()).trim()))
                .findFirst()
                .orElseThrow();
    }
}
