# Spec Delta

## Purpose

Defines runtime pacing controls and scrapeable measurements for synthetic order generation so load runs can be compared with the actual publisher behavior.

## ADDED Requirements

### Requirement: Accept the supported generation multipliers
The control endpoint SHALL accept exactly the multipliers `1`, `5`, `10`, `20`, `30`, `40`, and `50`, and SHALL continue reporting the selected multiplier and nominal interval.

#### Scenario: Select an intermediate load level
- **WHEN** a caller selects `20`, `30`, or `40`
- **THEN** the endpoint reports that multiplier and its nominal interval and the generator uses that interval for subsequent pacing

#### Scenario: Reject an unsupported load level
- **WHEN** a caller selects a value outside the supported set
- **THEN** the endpoint returns a client error and leaves the active multiplier unchanged

### Requirement: Preserve serial publishing and nominal-rate semantics
The generator SHALL continue to submit one order at a time, and SHALL identify the selected multiplier as nominal pacing rather than a guaranteed publish throughput.

#### Scenario: Broker publishing is slower than nominal pacing
- **WHEN** broker confirmations or retries delay a publication
- **THEN** the generator waits for that publication to finish before submitting the next order and its measured throughput may be below the nominal rate

### Requirement: Expose bounded publisher throughput metrics
The generator SHALL expose Prometheus-format measurements for successfully confirmed and routable orders, publish attempts and retries, publish duration, current multiplier, and the timestamp of the last successful publication.

#### Scenario: A publication succeeds or retries
- **WHEN** a publication is positively confirmed and is not returned, or a publication attempt fails and is retried
- **THEN** the successful-order and retry measurements reflect the respective outcomes and the last-success timestamp changes only after a successful publication

#### Scenario: Prometheus scrapes generator metrics
- **WHEN** Prometheus requests the generator's metrics endpoint
- **THEN** it receives the current multiplier and publisher measurements without order IDs, payload values, or other per-order data as metric labels
