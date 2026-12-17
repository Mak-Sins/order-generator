# Design

## Context

`OrderFactory` currently creates typed V1 orders using an injected clock and random generator. Contract tests load the platform V1 schema, and the RabbitMQ publisher sends the serialized order body unchanged. The Online and In-Store Order Services accept V2 DELIVERY orders, but the Router currently rejects every version except V1. See `proposal.md` and `specs/order-generation/spec.md`.

## Goals / Non-Goals

**Goals:**
- Keep the existing random ONLINE/IN_STORE selection, UUID and timestamp generation, item count, product selection, quantity range, cadence, and publishing/retry behavior.
- Add the V2 delivery fields and generate addresses accepted by the canonical contract and downstream services.
- Validate the generated V2 messages against the platform-owned schema.

**Non-Goals:**
- Add V3 `simulatedLocation`, courier offer decisions, or location-based driver selection.
- Change Router, either Order Service, Delivery Service, RabbitMQ topology, or generator scheduling.
- Add a runtime dependency on the platform repository.

## Decisions

- **Generate V2 DELIVERY for every order type.** Keep the existing random `orderType`; set `schemaVersion` to 2 and `fulfillmentType` to `DELIVERY` for both ONLINE and IN_STORE. This matches the user's requested delivery-focused generator output and both services' V2 validation behavior.
- **Model delivery data as typed order fields.** Extend the typed order message with fulfillment type and a delivery-address value containing city, street name, and house number. Keep V2-specific values explicit rather than serializing untyped ad-hoc JSON.
- **Sample from supported address values.** Use the exact city and street values accepted by the canonical V2 schema and downstream validators, with house numbers from 1 through 50. Use the existing injected random generator so address selection remains deterministic in tests. Keep these values in generator code and use contract tests to catch schema drift instead of loading platform files at runtime.
- **Retain the existing publication boundary.** Serialize the V2 record once and continue using the same configured RabbitMQ publisher and retry behavior. Retries must keep the same UUID and serialized body. Update the integration test to use generated V2 messages while keeping RabbitMQ configuration unchanged.
- **Keep Router compatibility as a deployment prerequisite.** This change does not edit Router code. Because the current Router accepts only V1, V2 generator output must not be enabled until the separate Router V2 change is implemented and deployed. Do not claim that RabbitMQ publisher confirmation means downstream processing succeeded.
- **Use the canonical V2 contract in tests.** Load `order-v2.schema.json` and validate generated ONLINE and IN_STORE DELIVERY orders, plus the platform's V2 fixtures. Keep tests for both order types, address validity, and existing item constraints.

## Risks / Trade-offs

- [Risk] A generated address value drifts from a downstream validator → Sample only canonical supported values and validate generated messages against the shared V2 schema.
- [Risk] V2 orders are emitted before Router V2 support is deployed → Treat Router compatibility as a release prerequisite and enable the generator only afterward.
- [Risk] Changing the default from V1 to V2 breaks consumers that only accept V1 → Keep this as an explicit contract-version change and retain the prior generator image as the rollback path.

## Migration Plan

1. Implement and verify Router support for order V2 in its own repository before enabling the new generator output.
2. Build the generator and run its contract tests against the platform V2 schema and fixtures.
3. Start the generator only when the Router and both Order Services are ready; verify V2 orders are accepted and delivery requests are produced.
4. Roll back by stopping the generator and restoring the prior V1 generator image if downstream V2 processing is not ready.
