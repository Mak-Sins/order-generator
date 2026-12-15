# Spec Delta

## Purpose

Generates valid version 3 delivery orders that exercise online and in-store routing and provide the simulated destination required by Delivery dispatch.

## ADDED Requirements

### Requirement: Generated orders conform to the delivery-capable order contract
The generator MUST emit version 3 DELIVERY orders with valid common fields, a supported address, and a simulated destination that is not restaurant location 3.

#### Scenario: Generated online orders are valid deliveries
- **WHEN** the generator creates an ONLINE order
- **THEN** the message has schema version 3, DELIVERY fulfillment, a valid address, and a simulated location from 1, 2, or 4 through 8

#### Scenario: Generated in-store orders are valid deliveries
- **WHEN** the generator creates an IN_STORE order
- **THEN** the message has schema version 3, DELIVERY fulfillment, a valid address, and a simulated location from 1, 2, or 4 through 8

#### Scenario: Generated order retains valid common fields
- **WHEN** any generated order is created
- **THEN** it has a UUID `orderId`, an ISO-8601 `submittedAt`, and at least one item with a non-empty product ID and positive integer quantity

### Requirement: Generated orders continue through the existing publisher
The generator MUST publish generated V3 order JSON through its existing configured RabbitMQ flow without changing the order body during publication.

#### Scenario: Generated V3 order is submitted
- **WHEN** the generation loop publishes a generated order
- **THEN** the configured Router input receives the V3 order body
