# Design

## Context

`OrderFactory` currently creates typed V1 messages using an injected clock and random generator. Its contract test validates generated orders against the platform V1 schema. See `proposal.md` and `specs/order-generation/spec.md`.

## Goals / Non-Goals

**Goals:**
- Generate V3 delivery messages that pass the canonical contract and exercise both downstream order routes.
- Keep order generation deterministic under the existing test clock/random source.

**Non-Goals:**
- Changing the publishing exchange, routing key, generation cadence, or retry behavior.
- Generating pickup orders in this delivery-focused demo stream.

## Decisions

- Extend the typed order model with fulfillment type, address, and simulated location; emit schema version 3 and DELIVERY fulfillment for both randomized order types.
- Select city, street, house number, and one of the allowed destinations using the existing injected random source. Use only locations 1, 2, 4, 5, 6, 7, and 8 so location 3 is impossible in generated delivery data.
- Update the contract test to load the canonical V3 schema and retain checks for both order types, non-empty items, and deterministic generation. Keep the existing publisher unchanged.

## Risks / Trade-offs

- [Risk] Generated address values drift from the platform schema → Use the canonical supported city/street/house-number constraints and validate against the platform schema in tests.
- [Risk] Switching the default generator version prevents it from exercising V1 → V1 compatibility remains covered by platform contract fixtures and Router tests; the generator's purpose is now to exercise the new delivery flow.

## Migration Plan

Enable the generator only after the platform contract, compatible Order Services, Router, and V2 Delivery consumer are deployed. Stop V3 generation before rollback, and drain or quarantine any V3 messages before reverting downstream services.
