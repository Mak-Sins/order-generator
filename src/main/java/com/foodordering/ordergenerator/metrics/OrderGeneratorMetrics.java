package com.foodordering.ordergenerator.metrics;

import io.prometheus.client.CollectorRegistry;
import io.prometheus.client.Counter;
import io.prometheus.client.Gauge;
import io.prometheus.client.Histogram;
import io.prometheus.client.exporter.common.TextFormat;

import java.io.IOException;
import java.io.Writer;
import java.util.Objects;

public final class OrderGeneratorMetrics {
    private final CollectorRegistry registry = new CollectorRegistry();
    private final Counter publishedOrders = Counter.build()
            .name("order_generator_published_orders")
            .help("Orders positively confirmed by RabbitMQ and not returned as unroutable.")
            .register(registry);
    private final Counter publishAttempts = Counter.build()
            .name("order_generator_publish_attempts")
            .help("Calls made to the order publisher, including retries.")
            .register(registry);
    private final Counter publishRetries = Counter.build()
            .name("order_generator_publish_retries")
            .help("Retry decisions made after an unsuccessful or unroutable publish.")
            .register(registry);
    private final Counter publishOutcomes = Counter.build()
            .name("order_generator_publish_outcomes")
            .help("Completed publish attempts by bounded outcome.")
            .labelNames("outcome")
            .register(registry);
    private final Histogram publishDuration = Histogram.build()
            .name("order_generator_publish_duration_seconds")
            .help("Time spent in each order publisher call, including broker confirmation.")
            .register(registry);
    private final Gauge generationMultiplier = Gauge.build()
            .name("order_generator_generation_multiplier")
            .help("Selected nominal order-generation multiplier.")
            .register(registry);
    private final Gauge lastSuccessfulPublishTimestamp = Gauge.build()
            .name("order_generator_last_successful_publish_timestamp_seconds")
            .help("Unix timestamp of the last positively confirmed and routable order, or zero before one.")
            .register(registry);

    public OrderGeneratorMetrics() {
        for (PublishOutcome outcome : PublishOutcome.values()) {
            publishOutcomes.labels(outcome.label);
        }
        generationMultiplier.set(1);
    }

    public void recordPublishAttempt() {
        publishAttempts.inc();
    }

    public void recordPublishOutcome(PublishOutcome outcome) {
        publishOutcomes.labels(Objects.requireNonNull(outcome).label).inc();
    }

    public void recordRetry() {
        publishRetries.inc();
    }

    public void recordSuccessfulPublish() {
        publishedOrders.inc();
        lastSuccessfulPublishTimestamp.set(System.currentTimeMillis() / 1000.0);
    }

    public void observePublishDuration(long durationNanos) {
        publishDuration.observe(Math.max(0L, durationNanos) / 1_000_000_000.0);
    }

    public void setGenerationMultiplier(int multiplier) {
        if (multiplier <= 0) {
            throw new IllegalArgumentException("Generation multiplier must be positive");
        }
        generationMultiplier.set(multiplier);
    }

    public void writePrometheusMetrics(Writer writer) throws IOException {
        TextFormat.write004(Objects.requireNonNull(writer), registry.metricFamilySamples());
    }

    public enum PublishOutcome {
        ACCEPTED("accepted"),
        RETURNED("returned"),
        FAILED("failed"),
        INTERRUPTED("interrupted"),
        ERROR("error");

        private final String label;

        PublishOutcome(String label) {
            this.label = label;
        }
    }
}
