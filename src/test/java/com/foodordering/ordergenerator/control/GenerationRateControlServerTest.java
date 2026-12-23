package com.foodordering.ordergenerator.control;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodordering.ordergenerator.metrics.OrderGeneratorMetrics;
import com.foodordering.ordergenerator.service.OrderFactory;
import com.foodordering.ordergenerator.service.OrderGenerationLoop;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenerationRateControlServerTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void appliesEverySupportedMultiplierAndReturnsItsNominalInterval() throws Exception {
        OrderGenerationLoop loop = newLoop();
        try (GenerationRateControlServer server = new GenerationRateControlServer(loop, objectMapper, 0)) {
            server.start();

            Map<Integer, Long> expectedIntervalsMillis = Map.of(
                    1, 5000L,
                    5, 1000L,
                    10, 500L,
                    20, 250L,
                    30, 166L,
                    40, 125L,
                    50, 100L);
            for (Map.Entry<Integer, Long> expected : expectedIntervalsMillis.entrySet()) {
                HttpResponse<String> response = send(
                        server.port(),
                        "PUT",
                        "{\"multiplier\":" + expected.getKey() + "}");
                JsonNode responseBody = objectMapper.readTree(response.body());

                assertEquals(200, response.statusCode());
                assertEquals(expected.getKey(), responseBody.path("multiplier").asInt());
                assertEquals(expected.getValue(), responseBody.path("intervalMillis").asLong());
                assertEquals(expected.getKey(), loop.multiplier());
            }
        }
    }

    @Test
    void rejectsMalformedAndUnsupportedRequestsWithoutChangingMultiplier() throws Exception {
        OrderGenerationLoop loop = newLoop();
        try (GenerationRateControlServer server = new GenerationRateControlServer(loop, objectMapper, 0)) {
            server.start();

            HttpResponse<String> malformedResponse = send(server.port(), "PUT", "{");
            HttpResponse<String> unsupportedResponse = send(server.port(), "PUT", "{\"multiplier\":2}");

            assertEquals(400, malformedResponse.statusCode());
            assertEquals(400, unsupportedResponse.statusCode());
            assertEquals(1, loop.multiplier());
        }
    }

    @Test
    void rejectsMethodsOtherThanPut() throws Exception {
        OrderGenerationLoop loop = newLoop();
        try (GenerationRateControlServer server = new GenerationRateControlServer(loop, objectMapper, 0)) {
            server.start();

            HttpResponse<String> response = send(server.port(), "POST", "{\"multiplier\":5}");

            assertEquals(405, response.statusCode());
            assertEquals("PUT", response.headers().firstValue("Allow").orElseThrow());
            assertEquals(1, loop.multiplier());
        }
    }

    @Test
    void exposesPrometheusMetricsAndTracksTheSelectedMultiplier() throws Exception {
        OrderGenerationLoop loop = newLoop();
        OrderGeneratorMetrics metrics = new OrderGeneratorMetrics();
        try (GenerationRateControlServer server =
                     new GenerationRateControlServer(loop, objectMapper, metrics, 0)) {
            server.start();

            HttpResponse<String> initialMetrics = scrape(server.port());
            assertEquals(200, initialMetrics.statusCode());
            assertTrue(initialMetrics.headers().firstValue("Content-Type")
                    .orElseThrow()
                    .startsWith("text/plain; version=0.0.4"));
            assertTrue(initialMetrics.body().contains("# TYPE order_generator_generation_multiplier gauge"));
            assertTrue(initialMetrics.body().contains("order_generator_generation_multiplier 1.0"));
            assertTrue(initialMetrics.body().contains("# TYPE order_generator_published_orders_total counter"));

            HttpResponse<String> rateResponse = send(server.port(), "PUT", "{\"multiplier\":20}");
            assertEquals(200, rateResponse.statusCode());

            HttpResponse<String> updatedMetrics = scrape(server.port());
            assertTrue(updatedMetrics.body().contains("order_generator_generation_multiplier 20.0"));
        }
    }

    private HttpResponse<String> send(int port, String method, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + port + "/control/generation-rate"))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> scrape(int port) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + port + "/metrics"))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static OrderGenerationLoop newLoop() {
        return new OrderGenerationLoop(new OrderFactory(), Duration.ofSeconds(5), order -> {
        });
    }
}
