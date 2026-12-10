# Tasks

## 1. Generator Application

- [x] 1.1 Scaffold the standalone Java 21 Maven application and environment-based configuration for RabbitMQ and the generation interval; verify the project builds and rejects invalid required configuration.
- [x] 1.2 Implement periodic generation of random version 1 orders using the platform contract and fixtures; verify generated messages have valid UUIDs, timestamps, item values, and can represent both order types.

## 2. RabbitMQ Publication

- [x] 2.1 Implement persistent publishing to the configured input exchange and routing key with mandatory routing, publisher confirms, and returned-message handling; verify the generator reports “Order Submitted” only after confirmed, routable publication.
- [x] 2.2 Retry an unconfirmed or unroutable order with its exact original payload and UUID using configurable capped backoff, blocking generation of a different order until success; verify these behaviors with broker-backed tests.

## 3. Container and Run Documentation

- [x] 3.1 Add a Java 21 Dockerfile and `.dockerignore` for the standalone producer; verify the image builds, runs as a non-root user, and can publish to the platform RabbitMQ input route.
- [x] 3.2 Document generator configuration, retry defaults, build/run commands, and the meaning of “Order Submitted”; verify the documented container command works on the platform Compose network.
