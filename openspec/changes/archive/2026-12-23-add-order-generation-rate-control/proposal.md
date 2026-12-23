# Proposal

## Why

Raising order volume currently means running additional generator containers, which is cumbersome for local stress testing. A runtime control API lets an operator raise or restore the nominal order-generation rate in one running generator without changing the existing sequential publishing and retry behavior.

## What Changes

- Add one HTTP control endpoint that selects a supported generation multiplier: 1x, 5x, 10x, or 50x.
- Keep 1x as the startup default and scale the configured generation interval by the selected multiplier; for the default five-second interval, the nominal delays are 5 s, 1 s, 500 ms, and 100 ms.
- Preserve serial order creation, publishing, and retry behavior. Effective throughput may be lower than the nominal rate when publishing or retries take time.
- Document the control endpoint and supported values.

## Capabilities

### New Capabilities
- `generation-rate-control`: Defines runtime selection of the Order Generator's nominal rate and its interaction with the existing sequential publish loop.

### Modified Capabilities

## Impact

- Order Generator runtime scheduling and HTTP control surface.
- Generator tests and README documentation.
- No RabbitMQ message contract or order-processing service changes.
