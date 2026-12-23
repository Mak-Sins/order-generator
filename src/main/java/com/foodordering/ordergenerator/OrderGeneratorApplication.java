package com.foodordering.ordergenerator;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.config.GeneratorConfig;
import com.foodordering.ordergenerator.control.GenerationRateControlServer;
import com.foodordering.ordergenerator.metrics.OrderGeneratorMetrics;
import com.foodordering.ordergenerator.service.OrderFactory;
import com.foodordering.ordergenerator.service.OrderGenerationLoop;
import com.foodordering.ordergenerator.service.OrderSubmissionService;
import com.foodordering.ordergenerator.service.RabbitOrderPublisher;

import java.io.IOException;

public final class OrderGeneratorApplication {
    private static final int CONTROL_PORT = 8091;

    private OrderGeneratorApplication() {
    }

    public static void main(String[] args) {
        GeneratorConfig config;
        try {
            config = GeneratorConfig.fromEnvironment(System.getenv());
        } catch (IllegalArgumentException exception) {
            System.err.println("Invalid order generator configuration: " + exception.getMessage());
            System.exit(2);
            return;
        }

        ObjectMapper objectMapper = new ObjectMapper();
        OrderGeneratorMetrics metrics = new OrderGeneratorMetrics();
        OrderSubmissionService submissionService = new OrderSubmissionService(
                new RabbitOrderPublisher(config),
                objectMapper,
                config.retryInitialDelay(),
                config.retryMaxDelay(),
                metrics);
        OrderGenerationLoop generationLoop = new OrderGenerationLoop(
                new OrderFactory(),
                config.generationInterval(),
                submissionService::submit);

        try (GenerationRateControlServer controlServer =
                     new GenerationRateControlServer(generationLoop, objectMapper, metrics, CONTROL_PORT)) {
            controlServer.start();
            Thread generationThread = Thread.currentThread();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                controlServer.close();
                generationThread.interrupt();
            }, "order-generator-shutdown"));
            try {
                generationLoop.run();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        } catch (IOException exception) {
            System.err.println("Could not start generation rate control server: " + exception.getMessage());
            System.exit(2);
        }
    }
}
