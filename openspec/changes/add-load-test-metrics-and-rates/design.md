# Design

## Context

The generator publishes sequentially and its control server already listens on the platform-mapped port 8091. The selected multiplier is nominal pacing; publisher confirmation latency and retries determine actual throughput. See `proposal.md` and the `load-generation` spec delta.

## Goals / Non-Goals

**Goals:**
- Preserve the single in-flight order behavior while supporting the selected rate levels.
- Expose the requested rate and actual broker-publish outcomes on a scrapeable endpoint.

**Non-Goals:**
- Publish concurrently to force a target throughput.
- Expose order identifiers, payload contents, or broker credentials in metrics.

## Decisions

- Keep the existing control endpoint and response shape; extend the accepted multiplier set to 1, 5, 10, 20, 30, 40, and 50. Invalid values remain client errors and do not change the active rate.
- Serve Prometheus metrics at `/metrics` on the existing control-server listener, avoiding a second port. Use one registry shared by the control and publisher paths.
- Record a successful-order counter only after a positive broker confirmation with no unroutable return. Record retries at the retry decision, publish duration per attempt, the active multiplier as a gauge, and the last-success timestamp only after an accepted publish.
- Use bounded outcome labels and derive actual orders per second from the successful-order counter. Never label metrics with an order ID or a free-form failure message.
- Test the exported metric contract and rate-control behavior in the existing unit-test suite; keep the platform scrape-target configuration in the separate platform change.

## Risks / Trade-offs

- [Risk] Metrics instrumentation could alter the publishing hot path → Keep updates local and non-blocking; retain the existing sequential publish flow.
- [Risk] The selected multiplier can be mistaken for achieved throughput → Name and document it as nominal pacing, and use the confirmed-order counter for actual throughput.
- [Risk] A new metrics library increases dependencies → Use the Prometheus client compatible with the existing Java runtime and expose only the required endpoint.

## Migration Plan

Deploy the generator with the existing control port and rate API. Existing supported multipliers continue to work; the additional rates become available without a platform port change. The platform's separate load-test change adds scraping. Rollback restores the previous rate set and removes the metrics endpoint without requiring data migration.
