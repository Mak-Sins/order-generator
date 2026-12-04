# Design

## Context

The generator repository currently has no application code. The workspace contract defines version 1 orders, and the platform Compose environment provides RabbitMQ at `rabbitmq:5672`. The Router's input exchange and routing key default to `orders.input.exchange` and `orders.input`; the generator must publish to the same configured route.

## Goals / Non-Goals

**Goals:**

- Keep the generator a small, independently runnable Java 21 producer.
- Generate schema-compatible examples without depending on a catalog or another runtime service.
- Avoid reporting broker acceptance until both publisher confirmation and routability are known.
- Preserve the current order across publication retries and prevent later generation from bypassing it.

**Non-Goals:**

- Add a customer-facing HTTP API, order processing, database persistence, or a local durable outbox.
- Guarantee that an unconfirmed in-memory order survives a generator process restart.
- Add a result/status channel from the Router or Order Services.
- Add monitoring infrastructure or graceful-shutdown behavior.

## Decisions

### Standalone Java 21 application

Use a Maven-packaged Java 21 application with a command-line entry point and the RabbitMQ Java client directly. The generator has no HTTP API or actuator requirements, so Spring Boot would add runtime and configuration overhead without supporting a needed behavior. A Spring Boot producer was considered for consistency with the other services but is not needed for this simulation.

### Generate one order at a time

Use a configurable generation interval, defaulting to five seconds. At each cycle, construct one new order with a UUID, current UTC timestamp, random supported order type, and one to three sample items with positive integer quantities. Use an internal sample product list; do not make catalog requests. Keep the generated body unchanged while that order is pending publication. Do not generate the next order until the pending one is confirmed and routable.

### Use the canonical contract and existing RabbitMQ route

Treat `food-ordering-platform/contracts/order-v1.schema.json` and its fixtures as the source of truth. Publish persistent messages to the configured input exchange and routing key, defaulting to `orders.input.exchange` and `orders.input` to match the Router. Configure broker host, port, user, and password through environment variables consistent with the platform Compose environment; do not embed credentials or duplicate the schema in the generator repository.

### Confirm before reporting submission

Enable publisher confirms and mandatory routing. Track returned messages alongside the corresponding publish attempt so that a broker confirm cannot be mistaken for successful routing. Only after a positive confirm and no return, write “Order Submitted” to standard output. This message means the broker accepted and routed the publication; it does not mean the Router or an Order Service processed it.

### Retry the same pending order

If publication is returned or not confirmed, retain the exact serialized body in memory and retry it with the original `orderId`. Use exponential delay starting at one second and cap the delay at 30 seconds; continue retrying until confirmation and routing succeed. While retrying, do not create another order. A confirmed publish whose confirmation is lost can be delivered again; preserving the ID and payload allows downstream idempotency to handle that duplicate.

The in-memory pending order is not a durable outbox. If the process stops before confirmation, the generator may lose that order and will not have reported it as submitted. Durable producer recovery is deferred because this service simulates a client rather than serving as a customer order-record system.

## Risks / Trade-offs

- **A lost confirm can cause duplicate broker delivery** → Keep the same `orderId` and body for retries; downstream services enforce idempotency.
- **Indefinite retries pause new generation during broker outages** → Cap the backoff delay and log connection and publish failures.
- **Process restart can discard an unconfirmed order** → Do not claim submission before confirmation; a durable outbox is explicitly outside this simulation's scope.
- **Sample product values do not reflect a real menu** → Keep them clearly illustrative and use only values valid under the shared schema.

## Migration Plan

No existing generator data or API needs migration. Build and run the standalone application in its own container on the platform Compose network, configure the same RabbitMQ input route as the Router, and validate generated messages against the platform fixtures. Rollback consists of stopping the generator container; it has no persistent state to migrate.

## Open Questions

None. Runtime style and retry behavior were selected for this change; configuration defaults are recorded above.
