# Proposal

## Why

The project needs a reproducible producer to exercise the asynchronous food-ordering flow without a real customer-facing client. A standalone order generator can create valid online and in-store orders and demonstrate broker-confirmed submission while keeping the message contract consistent with the platform.

## What Changes

- Add a Java 21 order-generator application that periodically creates random, valid version 1 order messages using the platform-owned contract.
- Publish persistent messages to the configured RabbitMQ input route using mandatory routing and publisher confirms.
- Report “Order Submitted” only after the broker confirms publication and the message is not returned as unroutable.
- Retain and reuse an order's UUID if its publication is unconfirmed or returned and a later attempt is made.
- Keep the service limited to generating and publishing orders; it will not route orders, persist processed orders, or expose a customer-facing API.

## Capabilities

### New Capabilities

- `order-generation`: Generate valid sample orders and submit them asynchronously to RabbitMQ with a broker-confirmed acknowledgment.

### Modified Capabilities

None.

## Impact

The change affects the `order-generator` repository, Java 21 runtime and RabbitMQ client dependencies, and integration with the platform repository's canonical order schema and fixtures. It does not change the shared message contract, Router behavior, or either Order Service API.
