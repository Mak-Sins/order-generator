package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.model.DeliveryAddress;
import com.foodordering.ordergenerator.model.FulfillmentType;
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
    private static final List<String> SUPPORTED_CITIES = List.of(
            "Beograd", "Novi Sad", "Niš", "Kragujevac", "Subotica");
    private static final List<String> SUPPORTED_STREET_NAMES = List.of(
            "Nigrutinova", "Moskrijeva", "Mikrijeva", "Teslina", "Ajnštajnova",
            "Duleta Pacova", "Maksimova", "Babina", "Dedina", "Ćalova", "Kevina",
            "Kevina Pantera", "Lebronova");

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

        DeliveryAddress deliveryAddress = new DeliveryAddress(
                randomElement(SUPPORTED_CITIES),
                randomElement(SUPPORTED_STREET_NAMES),
                random.nextInt(1, 51));

        return new OrderMessage(
                2,
                UUID.randomUUID(),
                orderType,
                Instant.now(clock).toString(),
                items,
                FulfillmentType.DELIVERY,
                deliveryAddress);
    }

    private String randomElement(List<String> values) {
        return values.get(random.nextInt(values.size()));
    }
}
