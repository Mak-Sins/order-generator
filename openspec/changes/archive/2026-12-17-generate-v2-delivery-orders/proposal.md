# Proposal

## Why

The Order Generator currently emits only version 1 orders, so generated traffic cannot request delivery. Changing its default message to the supported version 2 DELIVERY contract will let generated orders create delivery requests while preserving the generator's existing order mix and publishing behavior.

## What Changes

- **BREAKING:** Change generated orders from schema version 1 to schema version 2.
- Continue randomly generating both `ONLINE` and `IN_STORE` orders with the existing IDs, timestamps, items, and cadence, but mark every generated order as `DELIVERY`.
- Add a contract-valid `deliveryAddress` using the platform's supported cities, streets, and house-number range.
- Validate generated messages against the platform's canonical V2 order schema and retain the existing RabbitMQ publishing flow.

## Capabilities

### New Capabilities

- `order-generation`: generate valid V2 DELIVERY orders for both order types.

### Modified Capabilities

None.

## Impact

The typed order model, factory, contract tests, and generator documentation will change. The platform V2 order schema is the source of truth for delivery fields. The Online and In-Store Order Services already accept V2 DELIVERY orders, but the Router currently accepts only V1; Router V2 support is a separate prerequisite and must be implemented before enabling this generator output.
