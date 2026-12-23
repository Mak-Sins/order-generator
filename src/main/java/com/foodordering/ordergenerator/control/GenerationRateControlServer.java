package com.foodordering.ordergenerator.control;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.metrics.OrderGeneratorMetrics;
import com.foodordering.ordergenerator.service.OrderGenerationLoop;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.io.StringWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class GenerationRateControlServer implements AutoCloseable {
    private static final String CONTROL_PATH = "/control/generation-rate";
    private static final String METRICS_PATH = "/metrics";
    private static final int MAX_REQUEST_BODY_BYTES = 1024;

    private final OrderGenerationLoop generationLoop;
    private final ObjectMapper objectMapper;
    private final OrderGeneratorMetrics metrics;
    private final HttpServer server;
    private final ExecutorService requestExecutor;
    private boolean started;
    private boolean closed;

    public GenerationRateControlServer(
            OrderGenerationLoop generationLoop,
            ObjectMapper objectMapper,
            int port) throws IOException {
        this(generationLoop, objectMapper, new OrderGeneratorMetrics(), port);
    }

    public GenerationRateControlServer(
            OrderGenerationLoop generationLoop,
            ObjectMapper objectMapper,
            OrderGeneratorMetrics metrics,
            int port) throws IOException {
        this.generationLoop = Objects.requireNonNull(generationLoop);
        this.objectMapper = Objects.requireNonNull(objectMapper);
        this.metrics = Objects.requireNonNull(metrics);
        this.metrics.setGenerationMultiplier(generationLoop.multiplier());
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext(CONTROL_PATH, this::handleRateRequest);
        this.server.createContext(METRICS_PATH, this::handleMetricsRequest);
        this.requestExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "generation-rate-control");
            thread.setDaemon(false);
            return thread;
        });
        this.server.setExecutor(requestExecutor);
    }

    public synchronized void start() {
        if (started || closed) {
            throw new IllegalStateException("Generation rate control server cannot be started");
        }
        server.start();
        started = true;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (started) {
            server.stop(0);
        }
        requestExecutor.shutdown();
        try {
            if (!requestExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                requestExecutor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            requestExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void handleRateRequest(HttpExchange exchange) throws IOException {
        try {
            if (!CONTROL_PATH.equals(exchange.getRequestURI().getPath())) {
                sendError(exchange, 404, "Not found");
                return;
            }
            if (!"PUT".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "PUT");
                sendError(exchange, 405, "Method not allowed");
                return;
            }

            byte[] requestBody = exchange.getRequestBody().readNBytes(MAX_REQUEST_BODY_BYTES + 1);
            if (requestBody.length > MAX_REQUEST_BODY_BYTES) {
                sendError(exchange, 400, "Request body must not exceed 1024 bytes");
                return;
            }

            JsonNode request;
            try {
                request = objectMapper.readTree(requestBody);
            } catch (JsonProcessingException exception) {
                sendError(exchange, 400, "Request body must be valid JSON");
                return;
            }
            if (request == null || !request.isObject()) {
                sendError(exchange, 400, "Request body must be a JSON object");
                return;
            }

            JsonNode multiplier = request.get("multiplier");
            if (multiplier == null || !multiplier.isIntegralNumber() || !multiplier.canConvertToInt()) {
                sendError(exchange, 400, "multiplier must be an integer");
                return;
            }

            try {
                generationLoop.setMultiplier(multiplier.intValue());
            } catch (IllegalArgumentException exception) {
                sendError(exchange, 400, exception.getMessage());
                return;
            }
            metrics.setGenerationMultiplier(generationLoop.multiplier());

            Duration interval = generationLoop.currentInterval();
            sendJson(exchange, 200, Map.of(
                    "multiplier", generationLoop.multiplier(),
                    "intervalMillis", interval.toMillis()));
        } finally {
            exchange.close();
        }
    }

    private void handleMetricsRequest(HttpExchange exchange) throws IOException {
        try {
            if (!METRICS_PATH.equals(exchange.getRequestURI().getPath())) {
                sendError(exchange, 404, "Not found");
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                sendError(exchange, 405, "Method not allowed");
                return;
            }

            StringWriter metricsBody = new StringWriter();
            metrics.writePrometheusMetrics(metricsBody);
            byte[] responseBody = metricsBody.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(
                    "Content-Type",
                    "text/plain; version=0.0.4; charset=utf-8");
            exchange.sendResponseHeaders(200, responseBody.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(responseBody);
            }
        } finally {
            exchange.close();
        }
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, Map.of("error", message));
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] responseBody = objectMapper.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, responseBody.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(responseBody);
        }
    }
}
