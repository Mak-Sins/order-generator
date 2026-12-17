# Spec Delta

## Purpose

Generates contract-valid V2 DELIVERY orders that exercise online and in-store processing and create delivery requests.

## ADDED Requirements

### Requirement: Generated orders use the V2 DELIVERY contract
The generator MUST emit schema version 2 DELIVERY orders for both supported order types, with a delivery address accepted by the canonical platform contract.

#### Scenario: An online order is generated
- **WHEN** the generator creates an `ONLINE` order
- **THEN** the order has `schemaVersion` 2, `fulfillmentType` `DELIVERY`, and a valid `deliveryAddress`

#### Scenario: An in-store order is generated
- **WHEN** the generator creates an `IN_STORE` order
- **THEN** the order has `schemaVersion` 2, `fulfillmentType` `DELIVERY`, and a valid `deliveryAddress`

#### Scenario: A delivery address is generated
- **WHEN** the generator creates any V2 DELIVERY order
- **THEN** its address has a platform-supported city and street name and an integer house number from 1 through 50

### Requirement: Generated orders preserve existing order characteristics
The generator MUST retain its existing random selection of ONLINE and IN_STORE orders and its common order data constraints while adding the V2 delivery fields.

#### Scenario: Common order data is generated
- **WHEN** the generator creates an order
- **THEN** it has a UUID `orderId`, an ISO-8601 `submittedAt`, and one to three items with a non-empty product ID and a positive integer quantity

#### Scenario: Both order types continue to be generated
- **WHEN** the generator creates a sequence of orders
- **THEN** it continues to randomly generate both ONLINE and IN_STORE order types

### Requirement: V2 orders use the existing RabbitMQ publishing flow
The generator MUST publish each generated V2 order through its configured RabbitMQ route without changing the serialized order body during publication or retry.

#### Scenario: A V2 order is published
- **WHEN** RabbitMQ confirms and routes a generated order
- **THEN** the configured input route receives the same V2 order JSON that the generator serialized

#### Scenario: An order publication is retried
- **WHEN** publication of a generated order must be retried
- **THEN** the generator retries the same serialized order with the same `orderId`
