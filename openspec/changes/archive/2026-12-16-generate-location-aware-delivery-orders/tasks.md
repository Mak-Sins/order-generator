# Tasks

## 1. V3 Delivery Order Generation

- [ ] 1.1 Extend the typed order model and factory to generate V3 DELIVERY orders with valid addresses and destinations excluding location 3; update contract tests to validate generated orders against the platform V3 schema and confirm both order types are generated.

## 2. RabbitMQ Submission

- [ ] 2.1 Verify the existing generation/publishing flow preserves the V3 order body and reaches the configured Router input; update and run the Rabbit publisher integration test.
