package com.foodordering.ordergenerator.control;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

    private HttpResponse<String> send(int port, String method, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(
                        "http://127.0.0.1:" + port + "/control/generation-rate"))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static OrderGenerationLoop newLoop() {
        return new OrderGenerationLoop(new OrderFactory(), Duration.ofSeconds(5), order -> {
        });
    }
}
