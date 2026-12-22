# Tasks

## 1. Add runtime pacing control

- [x] 1.1 Implement thread-safe multiplier state for 1, 5, 10, and 50 and update the sequential generation loop to recalculate its wait when the rate changes; add tests for the nominal intervals, startup default, changed waits, and serial handling, and verify with the targeted generation-loop tests.

## 2. Expose and document the control API

- [ ] 2.1 Add the `PUT /control/generation-rate` HTTP server on port 8091 with valid and invalid request handling, response details, and orderly shutdown; add HTTP tests and verify with `mvn test`.
- [ ] 2.2 Document the supported multipliers, nominal-versus-actual throughput, and a host `curl.exe` example in the Order Generator README; verify the documented method, path, port, and JSON body match the API contract.
