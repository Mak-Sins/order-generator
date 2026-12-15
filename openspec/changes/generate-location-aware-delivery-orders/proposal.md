# Proposal

## Why

The Order Generator currently emits only V1 orders, which cannot exercise the new location-aware delivery path. It needs to produce contract-valid V3 delivery orders so the Compose demo can drive both Order Services and Delivery dispatch.

## What Changes

- Generate V3 delivery orders for both `ONLINE` and `IN_STORE` order types.
- Include a valid physical address and a random simulated destination from locations 1, 2, and 4 through 8.
- Preserve the generator's existing order-item, scheduling, and RabbitMQ publishing behavior.

## Capabilities

### New Capabilities

- `order-generation`: generate valid versioned orders suitable for exercising the delivery flow.

### Modified Capabilities

None.

## Impact

The generated order model/factory and contract tests that currently validate generated messages against the V1 schema. This changes the generator's default output version; it does not change the order-service contract.
