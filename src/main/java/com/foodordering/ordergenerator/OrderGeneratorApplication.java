package com.foodordering.ordergenerator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.config.GeneratorConfig;
import com.foodordering.ordergenerator.service.OrderFactory;
import com.foodordering.ordergenerator.service.OrderGenerationLoop;
import com.foodordering.ordergenerator.service.OrderSubmissionService;
import com.foodordering.ordergenerator.service.RabbitOrderPublisher;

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
        OrderSubmissionService submissionService = new OrderSubmissionService(
                new RabbitOrderPublisher(config),
                objectMapper,
                config.retryInitialDelay(),
                config.retryMaxDelay());
        OrderGenerationLoop generationLoop = new OrderGenerationLoop(
                new OrderFactory(),
                config.generationInterval(),
                submissionService::submit);
        generationLoop.run();
    }
}
