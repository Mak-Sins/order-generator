# Spec Delta

## Purpose

Allows an operator to select a predefined nominal order-generation rate at runtime for local stress testing without scaling the number of generator containers.

## ADDED Requirements

### Requirement: Select a supported generation multiplier at runtime
The generator SHALL start at 1x and support only the multipliers 1, 5, 10, and 50. The selected multiplier SHALL divide the configured base generation interval; with the default five-second interval, the nominal delays are 5 seconds, 1 second, 500 milliseconds, and 100 milliseconds. A process restart SHALL restore 1x.

#### Scenario: Start with the default generation rate
- **WHEN** the generator starts
- **THEN** it uses 1x and the configured base interval, which defaults to five seconds

#### Scenario: Select a supported multiplier
- **WHEN** an operator selects 1x, 5x, 10x, or 50x
- **THEN** the generator applies the corresponding base interval divided by that multiplier to subsequent order pacing

#### Scenario: Change the multiplier while waiting
- **GIVEN** the generator is waiting between successful submissions
- **WHEN** the selected multiplier changes
- **THEN** the wait is recalculated using the new multiplier without restarting the process

### Requirement: Control the generation multiplier over HTTP
The generator SHALL expose `PUT /control/generation-rate` on port 8091, accepting a JSON object with an integer `multiplier` of 1, 5, 10, or 50. A successful response SHALL report the selected multiplier and nominal interval; malformed or unsupported requests SHALL return HTTP 400 without changing the active multiplier.

#### Scenario: Apply a valid rate-control request
- **WHEN** an operator sends a valid request to set a supported multiplier
- **THEN** the endpoint returns HTTP 200 with the selected multiplier and nominal interval

#### Scenario: Reject an invalid rate-control request
- **WHEN** an operator sends malformed JSON or an unsupported multiplier
- **THEN** the endpoint returns HTTP 400 and leaves the active multiplier unchanged

### Requirement: Keep order publication sequential at every multiplier
The generator MUST finish publishing or retrying the current order before creating another order. Selecting a faster multiplier MUST NOT create concurrent submissions or alter the existing retry and same-order retry behavior; actual throughput may therefore be lower than the nominal rate.

#### Scenario: Broker publication is pending or retrying
- **GIVEN** an order has not yet been accepted and routable by RabbitMQ
- **WHEN** a faster generation multiplier is selected
- **THEN** the generator continues retrying that same order and does not create another order until it is accepted
