package com.foodordering.ordergenerator.service;

import com.foodordering.ordergenerator.config.GeneratorConfig;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.Return;
import com.rabbitmq.client.ShutdownSignalException;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

public final class RabbitOrderPublisher implements OrderMessagePublisher {
    private final GeneratorConfig config;

    public RabbitOrderPublisher(GeneratorConfig config) {
        this.config = config;
    }

    @Override
    public PublishResult publish(byte[] body) throws InterruptedException {
        String publishAttemptId = UUID.randomUUID().toString();
        AtomicReference<Return> returnedMessage = new AtomicReference<>();
        AtomicReference<Boolean> confirmed = new AtomicReference<>();
        AtomicLong publishSequence = new AtomicLong(-1);
        CountDownLatch confirmLatch = new CountDownLatch(1);

        ConnectionFactory connectionFactory = new ConnectionFactory();
        connectionFactory.setHost(config.rabbitMqHost());
        connectionFactory.setPort(config.rabbitMqPort());
        connectionFactory.setUsername(config.rabbitMqUser());
        connectionFactory.setPassword(config.rabbitMqPassword());
        connectionFactory.setConnectionTimeout(Math.toIntExact(config.rabbitMqConnectionTimeout().toMillis()));

        try (Connection connection = connectionFactory.newConnection("order-generator");
             Channel channel = connection.createChannel()) {
            channel.confirmSelect();
            channel.addReturnListener(returned -> {
                if (publishAttemptId.equals(returned.getProperties().getMessageId())) {
                    returnedMessage.set(returned);
                }
            });
            channel.addConfirmListener(
                    (sequenceNumber, multiple) -> recordConfirmation(
                            sequenceNumber, multiple, true, publishSequence, confirmed, confirmLatch),
                    (sequenceNumber, multiple) -> recordConfirmation(
                            sequenceNumber, multiple, false, publishSequence, confirmed, confirmLatch));

            publishSequence.set(channel.getNextPublishSeqNo());
            AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder()
                    .contentType("application/json")
                    .deliveryMode(2)
                    .messageId(publishAttemptId)
                    .build();
            channel.basicPublish(
                    config.inputExchange(),
                    config.inputRoutingKey(),
                    true,
                    properties,
                    body);

            boolean confirmReceived = confirmLatch.await(
                    config.publisherConfirmTimeout().toMillis(), TimeUnit.MILLISECONDS);
            if (!confirmReceived) {
                return PublishResult.failed("Publisher confirmation timed out");
            }
            if (!Boolean.TRUE.equals(confirmed.get())) {
                return PublishResult.failed("RabbitMQ negatively acknowledged the publication");
            }

            Return returned = returnedMessage.get();
            if (returned != null) {
                return PublishResult.returned(
                        "Unroutable publication (reply " + returned.getReplyCode() + ": "
                                + returned.getReplyText() + ")");
            }
            return PublishResult.accepted();
        } catch (IOException | TimeoutException | ShutdownSignalException exception) {
            return PublishResult.failed(exception.getMessage() == null
                    ? exception.getClass().getSimpleName()
                    : exception.getMessage());
        }
    }

    private static void recordConfirmation(
            long sequenceNumber,
            boolean multiple,
            boolean ack,
            AtomicLong publishSequence,
            AtomicReference<Boolean> confirmed,
            CountDownLatch confirmLatch) {
        long expectedSequence = publishSequence.get();
        if (multiple ? sequenceNumber >= expectedSequence : sequenceNumber == expectedSequence) {
            confirmed.set(ack);
            confirmLatch.countDown();
        }
    }
}
