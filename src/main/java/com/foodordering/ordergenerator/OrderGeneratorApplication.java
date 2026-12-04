package com.foodordering.ordergenerator;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.config.GeneratorConfig;
import com.foodordering.ordergenerator.service.OrderFactory;
import com.foodordering.ordergenerator.service.OrderGenerationLoop;

public final class OrderGeneratorApplication {
    private OrderGeneratorApplication() {
    }

    public static void main(String[] args) throws InterruptedException {
        GeneratorConfig config;
        try {
            config = GeneratorConfig.fromEnvironment(System.getenv());
        } catch (IllegalArgumentException exception) {
            System.err.println("Invalid order generator configuration: " + exception.getMessage());
            System.exit(2);
            return;
        }

        ObjectMapper objectMapper = new ObjectMapper();
        OrderGenerationLoop generationLoop = new OrderGenerationLoop(
                new OrderFactory(),
                config.generationInterval(),
                order -> printPreview(objectMapper, order));
        generationLoop.run();
    }

    private static void printPreview(ObjectMapper objectMapper, com.foodordering.ordergenerator.model.OrderMessage order) {
        try {
            System.out.println("Generated sample order (not submitted): " + objectMapper.writeValueAsString(order));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize generated order", exception);
        }
    }
}
