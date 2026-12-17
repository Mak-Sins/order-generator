package com.foodordering.ordergenerator.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.config.GeneratorConfig;
import com.foodordering.ordergenerator.model.OrderMessage;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.GetResponse;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RABBITMQ_TEST_HOST", matches = ".+")
class RabbitOrderPublisherIntegrationTest {
    @Test
    void confirmsAndRoutesPersistentMessageToConfiguredInputRoute() throws Exception {
        String exchange = "generator-test-" + UUID.randomUUID();
        String routingKey = "order.input";
        String queue = "generator-test-queue-" + UUID.randomUUID();
        declareBoundQueue(exchange, routingKey, queue);

        ObjectMapper objectMapper = new ObjectMapper();
        OrderMessage order = new OrderFactory().create();
        byte[] body = objectMapper.writeValueAsBytes(order);
        PublishResult result = new RabbitOrderPublisher(config(exchange, routingKey)).publish(body);

        assertTrue(result.isAcceptedAndRoutable(), result.failureReason());
        try (Connection connection = openConnection(); Channel channel = connection.createChannel()) {
            GetResponse delivered = channel.basicGet(queue, false);
            assertTrue(delivered != null, "Confirmed publication should be available on the bound queue");
            assertArrayEquals(body, delivered.getBody());
            var deliveredOrder = objectMapper.readTree(delivered.getBody());
            assertEquals(2, deliveredOrder.path("schemaVersion").intValue());
            assertEquals("DELIVERY", deliveredOrder.path("fulfillmentType").textValue());
            assertEquals(order.orderId().toString(), deliveredOrder.path("orderId").textValue());
            assertEquals(2, delivered.getProps().getDeliveryMode());
            assertEquals("application/json", delivered.getProps().getContentType());
        }
    }

    @Test
    void reportsMandatoryUnroutableReturnEvenWhenBrokerConfirms() throws Exception {
        String exchange = "generator-test-" + UUID.randomUUID();
        declareExchange(exchange);

        PublishResult result = new RabbitOrderPublisher(config(exchange, "unbound.route"))
                .publish("{\"schemaVersion\":1}".getBytes(StandardCharsets.UTF_8));

        assertTrue(result.confirmed());
        assertTrue(result.returned());
        assertFalse(result.isAcceptedAndRoutable());
        assertTrue(result.failureReason().contains("Unroutable"));
    }

    @Test
    void retriesAnUnroutableOrderUnchangedUntilTheRouteIsAvailable() throws Exception {
        String exchange = "generator-test-" + UUID.randomUUID();
        String routingKey = "order.input";
        String queue = "generator-test-queue-" + UUID.randomUUID();
        declareQueue(exchange, queue);

        GeneratorConfig config = config(exchange, routingKey);
        RabbitOrderPublisher rabbitPublisher = new RabbitOrderPublisher(config);
        List<byte[]> publishedBodies = new ArrayList<>();
        AtomicInteger attempts = new AtomicInteger();
        List<String> submittedMessages = new ArrayList<>();
        OrderMessage order = new OrderFactory().create();
        OrderMessagePublisher publisher = body -> {
            publishedBodies.add(body.clone());
            return rabbitPublisher.publish(body);
        };
        OrderSubmissionService submissionService = new OrderSubmissionService(
                publisher,
                new ObjectMapper(),
                Duration.ofMillis(1),
                Duration.ofMillis(2),
                SleeperNoWait.INSTANCE,
                submittedMessages::add,
                failure -> {
                    if (attempts.getAndIncrement() == 0) {
                        bindQueue(exchange, routingKey, queue);
                    }
                });

        submissionService.submit(order);

        assertEquals(2, publishedBodies.size());
        assertArrayEquals(publishedBodies.get(0), publishedBodies.get(1));
        assertEquals(List.of("Order Submitted: " + order.orderId()), submittedMessages);
        var publishedOrder = new ObjectMapper().readTree(publishedBodies.get(0));
        assertEquals(2, publishedOrder.path("schemaVersion").intValue());
        assertEquals("DELIVERY", publishedOrder.path("fulfillmentType").textValue());
        assertEquals(order.orderId().toString(), publishedOrder.path("orderId").textValue());
        try (Connection connection = openConnection(); Channel channel = connection.createChannel()) {
            GetResponse delivered = channel.basicGet(queue, false);
            assertTrue(delivered != null);
            assertArrayEquals(publishedBodies.get(0), delivered.getBody());
        }
    }

    private void declareQueue(String exchange, String queue) throws Exception {
        try (Connection connection = openConnection(); Channel channel = connection.createChannel()) {
            channel.exchangeDeclare(exchange, "direct", true);
            channel.queueDeclare(queue, true, false, false, null);
        }
    }

    private void bindQueue(String exchange, String routingKey, String queue) {
        try (Connection connection = openConnection(); Channel channel = connection.createChannel()) {
            channel.queueBind(queue, exchange, routingKey);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not bind the test queue", exception);
        }
    }

    private void declareBoundQueue(String exchange, String routingKey, String queue) throws Exception {
        try (Connection connection = openConnection(); Channel channel = connection.createChannel()) {
            channel.exchangeDeclare(exchange, "direct", true);
            channel.queueDeclare(queue, true, false, false, null);
            channel.queueBind(queue, exchange, routingKey);
        }
    }

    private void declareExchange(String exchange) throws Exception {
        try (Connection connection = openConnection(); Channel channel = connection.createChannel()) {
            channel.exchangeDeclare(exchange, "direct", true);
        }
    }

    private Connection openConnection() throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(System.getenv("RABBITMQ_TEST_HOST"));
        factory.setPort(Integer.parseInt(System.getenv("RABBITMQ_TEST_PORT")));
        factory.setUsername(System.getenv("RABBITMQ_TEST_USER"));
        factory.setPassword(System.getenv("RABBITMQ_TEST_PASSWORD"));
        return factory.newConnection("order-generator-integration-test");
    }

    private GeneratorConfig config(String exchange, String routingKey) {
        return new GeneratorConfig(
                System.getenv("RABBITMQ_TEST_HOST"),
                Integer.parseInt(System.getenv("RABBITMQ_TEST_PORT")),
                System.getenv("RABBITMQ_TEST_USER"),
                System.getenv("RABBITMQ_TEST_PASSWORD"),
                Duration.ofSeconds(2),
                Duration.ofSeconds(5),
                exchange,
                routingKey,
                Duration.ofSeconds(5),
                Duration.ofSeconds(1),
                Duration.ofSeconds(30));
    }

    private enum SleeperNoWait implements OrderSubmissionService.Sleeper {
        INSTANCE;

        @Override
        public void sleep(long milliseconds) {
        }
    }
}
