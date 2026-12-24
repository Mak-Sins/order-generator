# Tasks

## 1. Extend rate control

- [x] 1.1 Accept exactly 1x, 5x, 10x, 20x, 30x, 40x, and 50x while preserving the current response and rejection behavior; test every supported and unsupported value with the generator unit suite.
- [x] 1.2 Update the rate-control documentation with the full multiplier table and nominal-rate caveat; verify the documented PowerShell request examples are valid JSON and match the endpoint.

## 2. Expose actual publishing measurements

- [x] 2.1 Add the Prometheus metrics endpoint and record successful routable publishes, attempts/retries, publish duration, active multiplier, and last-success timestamp without order-specific labels; add focused metric tests and run the full Maven test suite.
- [x] 2.2 Document `/metrics`, metric meanings, and the distinction between nominal pacing and actual throughput; verify the documented endpoint and control API paths match the implementation.
