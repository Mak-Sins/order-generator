# Spec Delta

## Purpose

Defines how the order generator creates valid sample food orders and submits them to RabbitMQ without reporting success before the broker accepts and routes them.

## ADDED Requirements

### Requirement: Generate valid random orders
The generator MUST periodically create sample orders conforming to the platform-owned version 1 order contract, selecting `ONLINE` or `IN_STORE` at random and generating a UUID, timestamp, and valid items.

#### Scenario: An order is generated
- **WHEN** a generation cycle creates an order
- **THEN** the message has `schemaVersion` 1, a UUID `orderId`, a supported `orderType`, an ISO-8601 `submittedAt`, and at least one item with a non-empty `productId` and positive integer `quantity`

#### Scenario: Both order types are supported
- **WHEN** the generator creates orders over multiple generation cycles
- **THEN** it can produce both `ONLINE` and `IN_STORE` orders

### Requirement: Generate orders on a configurable schedule
The generator MUST create orders at a configured periodic interval and MUST wait for the current order to be accepted before generating the next order.

#### Scenario: Generation interval elapses
- **WHEN** the configured interval elapses and no order is awaiting publication
- **THEN** the generator creates one new order for publication

#### Scenario: Previous order is awaiting broker acceptance
- **WHEN** publication of the current order has not been confirmed and routed
- **THEN** the generator does not generate a different order

### Requirement: Publish orders with broker-confirmed acknowledgment
The generator MUST publish persistent order messages to the configured RabbitMQ input route with mandatory routing and publisher confirms, and report “Order Submitted” only after confirmation and no unroutable return.

#### Scenario: Broker confirms and routes an order
- **WHEN** RabbitMQ confirms publication and does not return the order as unroutable
- **THEN** the generator reports “Order Submitted” and proceeds to its next generation cycle

#### Scenario: Broker confirms but returns an order
- **WHEN** RabbitMQ confirms publication but returns the message as unroutable
- **THEN** the generator does not report “Order Submitted”

#### Scenario: Broker does not confirm publication
- **WHEN** RabbitMQ does not confirm publication
- **THEN** the generator does not report “Order Submitted”

### Requirement: Retry failed publication without changing the order
The generator MUST retry an unconfirmed or unroutable publication using the same order UUID and payload, with configurable backoff, and MUST NOT report submission until a retry is confirmed and routed.

#### Scenario: A publication attempt fails
- **WHEN** an order publication is unconfirmed or returned as unroutable
- **THEN** the generator retains that order and retries it after the configured backoff without changing its UUID or payload

#### Scenario: A retry succeeds
- **WHEN** a retry of the retained order is confirmed and not returned as unroutable
- **THEN** the generator reports “Order Submitted” for that order and may generate the next order
