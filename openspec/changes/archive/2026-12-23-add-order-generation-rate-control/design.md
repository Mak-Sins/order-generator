# Design

## Context

See proposal.md for motivation and specs/generation-rate-control/spec.md for the API and rate behavior. The generator is a plain Java 21 process: its main thread runs a sequential loop with a fixed interval, and each submission blocks through RabbitMQ confirmation and any retries. The project already includes Jackson but has no HTTP server.

## Goals / Non-Goals

**Goals:**
- Allow one running generator instance to change its nominal pacing without a restart.
- Keep order creation and RabbitMQ submission sequential and preserve existing retry behavior.
- Keep the control server lightweight and locally reachable through the platform Compose setup.

**Non-Goals:**
- Guarantee a fixed orders-per-second throughput when publishing or retries take longer than the configured interval.
- Add concurrent publishing, multiple generator workers, or persistent rate settings.
- Change order schemas, RabbitMQ topology, or order-processing services.

## Decisions

- Use the JDK HTTP server on container port 8091 and the existing Jackson mapper to handle the JSON control request. This avoids adding a web framework to a small standalone producer; Spring Boot or another embedded server would add dependencies without being needed for one control route.
- Keep the selected multiplier in thread-safe in-memory rate state shared by the request handler and generation loop. The loop computes the pacing interval from the configured base interval and multiplier. A rate update wakes and recalculates an inter-order wait; it does not interrupt an active publish or retry. Startup initializes to 1x.
- Run the control server independently from the sequential generation loop and stop both during JVM shutdown. The platform Compose change publishes port 8091 only on host loopback, while the service remains reachable by containers on its private network.
- Treat the multipliers as nominal pacing. Preserve the existing one-order-at-a-time flow and retry backoff rather than introducing concurrency to chase a strict throughput target.

## Risks / Trade-offs

- A local caller can change the generator's load without authentication → publish the host port only on `127.0.0.1` and keep the container on the private Compose network.
- RabbitMQ confirmation latency and retry delays reduce delivered throughput below the selected nominal rate → return the nominal interval in the control response and document that it is not a throughput guarantee.
- Runtime rate state is lost on restart → initialize at 1x as specified; operators can select another rate after restart.

## Migration Plan

No persistent data or RabbitMQ migration is required. Build and start the updated Order Generator; the default remains 1x. Apply the separate platform Compose change to access the control API from the host, then use 1x to restore the baseline rate.
