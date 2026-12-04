package com.foodordering.ordergenerator.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratorConfigTest {
    private static final Map<String, String> REQUIRED_ENVIRONMENT = Map.of(
            "RABBITMQ_USER", "generator",
            "RABBITMQ_PASSWORD", "test-password");

    @Test
    void appliesPlatformCompatibleDefaults() {
        GeneratorConfig config = GeneratorConfig.fromEnvironment(REQUIRED_ENVIRONMENT);

        assertEquals("rabbitmq", config.rabbitMqHost());
        assertEquals(5672, config.rabbitMqPort());
        assertEquals("orders.input.exchange", config.inputExchange());
        assertEquals("orders.input", config.inputRoutingKey());
        assertEquals(Duration.ofSeconds(5), config.generationInterval());
    }

    @Test
    void requiresRabbitMqCredentials() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> GeneratorConfig.fromEnvironment(Map.of("RABBITMQ_USER", "generator")));

        assertTrue(exception.getMessage().contains("RABBITMQ_PASSWORD"));
    }

    @Test
    void rejectsInvalidRabbitMqPort() {
        Map<String, String> environment = Map.of(
                "RABBITMQ_USER", "generator",
                "RABBITMQ_PASSWORD", "test-password",
                "RABBITMQ_PORT", "not-a-port");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> GeneratorConfig.fromEnvironment(environment));

        assertTrue(exception.getMessage().contains("RABBITMQ_PORT"));
    }

    @Test
    void rejectsNonPositiveGenerationInterval() {
        Map<String, String> environment = Map.of(
                "RABBITMQ_USER", "generator",
                "RABBITMQ_PASSWORD", "test-password",
                "ORDER_GENERATOR_INTERVAL_SECONDS", "0");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> GeneratorConfig.fromEnvironment(environment));

        assertTrue(exception.getMessage().contains("ORDER_GENERATOR_INTERVAL_SECONDS"));
    }

    @Test
    void doesNotIncludeTheRabbitMqPasswordInItsStringRepresentation() {
        GeneratorConfig config = GeneratorConfig.fromEnvironment(REQUIRED_ENVIRONMENT);

        assertTrue(config.toString().contains("rabbitMqPassword=<redacted>"));
        assertFalse(config.toString().contains("test-password"));
    }
}
