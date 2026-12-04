package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.model.OrderItem;
import com.foodordering.ordergenerator.model.OrderMessage;
import com.foodordering.ordergenerator.model.OrderType;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;
import java.util.UUID;

public final class OrderFactory {
    private static final List<String> SAMPLE_PRODUCT_IDS = List.of("burger", "coffee", "salad", "sandwich");

    private final Clock clock;
    private final RandomGenerator random;

    public OrderFactory() {
        this(Clock.systemUTC(), new Random());
    }

    public OrderFactory(Clock clock, RandomGenerator random) {
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
    }

    public OrderMessage create() {
        OrderType[] orderTypes = OrderType.values();
        OrderType orderType = orderTypes[random.nextInt(orderTypes.length)];
        int itemCount = random.nextInt(1, 4);
        List<OrderItem> items = new ArrayList<>(itemCount);

        for (int i = 0; i < itemCount; i++) {
            String productId = SAMPLE_PRODUCT_IDS.get(random.nextInt(SAMPLE_PRODUCT_IDS.size()));
            int quantity = random.nextInt(1, 6);
            items.add(new OrderItem(productId, quantity));
        }

        return new OrderMessage(
                1,
                UUID.randomUUID(),
                orderType,
                Instant.now(clock).toString(),
                items);
    }
}
