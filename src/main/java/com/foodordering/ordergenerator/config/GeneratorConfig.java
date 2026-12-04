package com.foodordering.ordergenerator.config;

import java.time.Duration;
import java.util.Map;

public record GeneratorConfig(
        String rabbitMqHost,
        int rabbitMqPort,
        String rabbitMqUser,
        String rabbitMqPassword,
        String inputExchange,
        String inputRoutingKey,
        Duration generationInterval) {

    public static GeneratorConfig fromEnvironment(Map<String, String> environment) {
        return new GeneratorConfig(
                optionalValue(environment, "RABBITMQ_HOST", "rabbitmq"),
                parsePort(environment),
                requiredValue(environment, "RABBITMQ_USER"),
                requiredValue(environment, "RABBITMQ_PASSWORD"),
                optionalValue(environment, "ORDER_INPUT_EXCHANGE", "orders.input.exchange"),
                optionalValue(environment, "ORDER_INPUT_ROUTING_KEY", "orders.input"),
                parseGenerationInterval(environment));
    }

    @Override
    public String toString() {
        return "GeneratorConfig[rabbitMqHost=" + rabbitMqHost
                + ", rabbitMqPort=" + rabbitMqPort
                + ", rabbitMqUser=" + rabbitMqUser
                + ", rabbitMqPassword=<redacted>"
                + ", inputExchange=" + inputExchange
                + ", inputRoutingKey=" + inputRoutingKey
                + ", generationInterval=" + generationInterval + "]";
    }

    private static String requiredValue(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must be set to a non-empty value");
        }
        return value;
    }

    private static String optionalValue(Map<String, String> environment, String name, String defaultValue) {
        String value = environment.get(name);
        if (value == null) {
            return defaultValue;
        }
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static int parsePort(Map<String, String> environment) {
        String value = environment.getOrDefault("RABBITMQ_PORT", "5672");
        try {
            int port = Integer.parseInt(value);
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("RABBITMQ_PORT must be between 1 and 65535");
            }
            return port;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("RABBITMQ_PORT must be an integer", exception);
        }
    }

    private static Duration parseGenerationInterval(Map<String, String> environment) {
        String value = environment.getOrDefault("ORDER_GENERATOR_INTERVAL_SECONDS", "5");
        try {
            long seconds = Long.parseLong(value);
            if (seconds < 1) {
                throw new IllegalArgumentException("ORDER_GENERATOR_INTERVAL_SECONDS must be at least 1");
            }
            return Duration.ofSeconds(seconds);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("ORDER_GENERATOR_INTERVAL_SECONDS must be an integer", exception);
        }
    }
}
