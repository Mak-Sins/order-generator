# Proposal

## Why

The generator's configured multiplier describes nominal pacing, but serial publishing, broker confirmations, and retries can reduce the actual order rate. Supporting intermediate load levels and exposing publisher measurements will make controlled runs reproducible and show whether the requested rate is being achieved.

## What Changes

- Accept the explicit multipliers `1`, `5`, `10`, `20`, `30`, `40`, and `50` through the existing control endpoint.
- Expose Prometheus metrics for the selected multiplier, successfully confirmed and routable orders, publish retries, publish duration, and time of the last successful publish.
- Keep publishing serial and preserve the existing meaning of “Order Submitted”; the requested multiplier remains nominal, not a throughput guarantee.
- Document the added rates and metrics without including order-specific identifiers in metric labels.

## Capabilities

### New Capabilities
- `load-generation`: Defines runtime generation-rate control and observable broker-publish results for synthetic order generation.

### Modified Capabilities
- None.

## Impact

Affected code and tests in the generation-rate control server, generation loop, and order submission/publisher path; a Prometheus-format metrics endpoint on the existing control server; and the repository README. The platform repository will separately configure Prometheus to scrape the generator when its demo profile is running.
