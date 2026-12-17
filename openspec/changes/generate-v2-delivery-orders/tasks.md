# Tasks

## 1. V2 DELIVERY Order Generation

- [x] 1.1 Extend the typed order and address models and update the factory to emit schema V2 DELIVERY orders for both randomly selected order types; preserve existing item and timestamp generation and verify deterministic factory behavior with focused tests.
- [x] 1.2 Update `OrderFactoryContractTest` to validate generated ONLINE and IN_STORE orders against the canonical V2 schema and V2 fixtures, including address constraints and existing common fields; verify with `mvn -Dtest=OrderFactoryContractTest test`.

## 2. Publishing and Documentation

- [x] 2.1 Update `RabbitOrderPublisherIntegrationTest` to publish a generated V2 order and verify the configured route receives the unchanged body and retries preserve the same order ID; verify with the RabbitMQ integration test using its `RABBITMQ_TEST_*` environment variables.
- [x] 2.2 Update the README to document V2 DELIVERY output and the separate Router V2 prerequisite; verify the documented contract reference and run `mvn test`.
