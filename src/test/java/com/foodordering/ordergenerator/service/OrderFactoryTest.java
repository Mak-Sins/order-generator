package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.model.OrderMessage;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class OrderFactoryTest {
    @Test
    void seededRandomProducesRepeatableOrderFields() {
        Instant submittedAt = Instant.parse("2026-12-04T12:00:00Z");
        OrderFactory firstFactory = new OrderFactory(
                Clock.fixed(submittedAt, ZoneOffset.UTC),
                new Random(41));
        OrderFactory secondFactory = new OrderFactory(
                Clock.fixed(submittedAt, ZoneOffset.UTC),
                new Random(41));

        OrderMessage first = firstFactory.create();
        OrderMessage second = secondFactory.create();

        assertEquals(2, first.schemaVersion());
        assertEquals(second.schemaVersion(), first.schemaVersion());
        assertEquals(second.orderType(), first.orderType());
        assertEquals(second.submittedAt(), first.submittedAt());
        assertEquals(second.items(), first.items());
        assertEquals(second.fulfillmentType(), first.fulfillmentType());
        assertEquals(second.deliveryAddress(), first.deliveryAddress());
        assertNotEquals(first.orderId(), second.orderId());
    }
}
