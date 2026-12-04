package com.foodordering.ordergenerator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import com.foodordering.ordergenerator.model.OrderType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderFactoryContractTest {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static JsonSchema orderSchema;
    private static Path contractDirectory;

    @BeforeAll
    static void loadContract() throws IOException {
        String configuredDirectory = System.getProperty("platform.contracts.dir");
        if (configuredDirectory == null || configuredDirectory.isBlank()) {
            throw new IllegalStateException("Set platform.contracts.dir to the platform contracts directory");
        }

        contractDirectory = Path.of(configuredDirectory);
        Path schemaPath = contractDirectory.resolve("order-v1.schema.json");
        if (!Files.isRegularFile(schemaPath)) {
            throw new IllegalStateException("Platform order schema not found: " + schemaPath);
        }

        JsonNode schemaNode = OBJECT_MAPPER.readTree(schemaPath.toFile());
        orderSchema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V7).getSchema(schemaNode);
    }

    @Test
    void platformValidFixturesMatchTheCanonicalSchema() throws IOException {
        assertFixtureMatchesSchema("online-order.json", OrderType.ONLINE);
        assertFixtureMatchesSchema("in-store-order.json", OrderType.IN_STORE);
    }

    @Test
    void generatedOrdersMatchTheCanonicalSchemaAndIncludeBothOrderTypes() {
        OrderFactory factory = new OrderFactory(
                Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC),
                new Random(41));
        Set<OrderType> generatedTypes = EnumSet.noneOf(OrderType.class);

        for (int i = 0; i < 200; i++) {
            var order = factory.create();
            JsonNode orderJson = OBJECT_MAPPER.valueToTree(order);
            Set<ValidationMessage> errors = orderSchema.validate(orderJson);

            assertTrue(errors.isEmpty(), errors.toString());
            assertTrue(order.items().size() >= 1 && order.items().size() <= 3);
            assertTrue(order.items().stream().allMatch(item -> !item.productId().isBlank() && item.quantity() > 0));
            generatedTypes.add(order.orderType());
        }

        assertEquals(EnumSet.allOf(OrderType.class), generatedTypes);
    }

    private static void assertFixtureMatchesSchema(String fixtureName, OrderType expectedType) throws IOException {
        Path fixturePath = contractDirectory.resolve(Path.of("fixtures", "valid", fixtureName));
        assertTrue(Files.isRegularFile(fixturePath), "Platform fixture not found: " + fixturePath);

        JsonNode fixture = OBJECT_MAPPER.readTree(fixturePath.toFile());
        Set<ValidationMessage> errors = orderSchema.validate(fixture);

        assertTrue(errors.isEmpty(), errors.toString());
        assertEquals(expectedType.name(), fixture.path("orderType").asText());
    }
}
