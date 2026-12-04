package com.foodordering.ordergenerator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.model.OrderMessage;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
                failureMessages::add);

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
    }

    @Test
    void doesNotReportSubmissionForUnconfirmedOrReturnedOrders() {
        assertFalse(PublishResult.failed("confirm timed out").isAcceptedAndRoutable());
        assertFalse(PublishResult.returned("unroutable").isAcceptedAndRoutable());
        assertTrue(PublishResult.accepted().isAcceptedAndRoutable());
    }
}
