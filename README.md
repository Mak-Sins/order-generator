# Order Generator

The Order Generator is a standalone Java 21 producer for exercising the food-ordering flow. It periodically creates random version 2 DELIVERY orders for both ONLINE and IN_STORE order types and publishes them to RabbitMQ. Each order includes a delivery address accepted by the platform's canonical V2 contract. It exposes a small HTTP endpoint for changing its runtime generation rate and does not persist orders locally.

The Router must support order schema V2 before the generator is started. RabbitMQ publisher confirmation means that the message was accepted and routed by the broker; it does not confirm that the Router or an Order Service processed the order.

## Build the image

From this repository:

```powershell
docker build -t order-generator:local .
```

The image is built with Maven and Java 21, then runs the shaded JAR on a Java 21 JRE as a non-root user (UID/GID `10001`).

## Run with the platform RabbitMQ

The platform repository and this repository are expected to be sibling folders. First, start RabbitMQ from `food-ordering-platform`:

```powershell
Set-Location ..\food-ordering-platform
docker compose up -d --wait rabbitmq
```

The platform Compose network is `food-ordering-platform_platform`. Configure `RABBITMQ_USER` and `RABBITMQ_PASSWORD` in the platform `.env` file, then pass those values to the generator without adding credentials to the image or repository:

```powershell
$env:RABBITMQ_HOST = "rabbitmq"
$env:RABBITMQ_USER = "<RABBITMQ_USER from food-ordering-platform\.env>"
$env:RABBITMQ_PASSWORD = "<RABBITMQ_PASSWORD from food-ordering-platform\.env>"

docker run --rm --name order-generator `
  --network food-ordering-platform_platform `
  --env RABBITMQ_HOST `
  --env RABBITMQ_PORT=5672 `
  --env RABBITMQ_USER `
  --env RABBITMQ_PASSWORD `
  --env ORDER_INPUT_EXCHANGE=orders.input.exchange `
  --env ORDER_INPUT_ROUTING_KEY=orders.input `
  order-generator:local
```

Run the Router, or otherwise ensure that the configured exchange and input-queue binding exist, before starting the generator. Mandatory publishing will fail and retry if the route is missing. To inspect messages, use the configured input queue in the RabbitMQ management UI at <http://localhost:15672>.

## Control the generation rate

When running with the platform Compose demo and its host-loopback control-port mapping, set the rate with `PUT http://localhost:8091/control/generation-rate`. Send a JSON object containing `multiplier`; supported values are `1`, `5`, `10`, `20`, `30`, `40`, and `50`. The rate starts at 1x and resets to 1x after a restart.

With the default five-second base interval, the nominal pacing is:

| Multiplier | Nominal interval | Nominal rate |
| --- | --- | --- |
| 1x | 5 seconds | 0.2 orders/second |
| 5x | 1 second | 1 order/second |
| 10x | 500 milliseconds | 2 orders/second |
| 20x | 250 milliseconds | 4 orders/second |
| 30x | About 166.7 milliseconds | 6 orders/second |
| 40x | 125 milliseconds | 8 orders/second |
| 50x | 100 milliseconds | 10 orders/second |

For example, set 50x from PowerShell with `curl.exe`:

```powershell
curl.exe --request PUT `
  --header "Content-Type: application/json" `
  --data '{"multiplier":50}' `
  http://localhost:8091/control/generation-rate
```

The response reports the selected multiplier and nominal interval, for example `{"multiplier":50,"intervalMillis":100}`. Set `"multiplier":1` to return to the baseline. Unsupported values or malformed JSON return HTTP 400 without changing the current rate.

These are nominal rates derived by dividing the configured base interval by the selected multiplier. The generator still creates and submits one order at a time; RabbitMQ publish latency and retries can lower the actual rate. It does not create concurrent submissions to meet a target throughput, so the selected multiplier is not a guarantee of achieved throughput.

## Configuration

RabbitMQ credentials are required. The other values can be set as container environment variables:

| Variable | Default | Description |
| --- | --- | --- |
| `RABBITMQ_HOST` | `rabbitmq` | RabbitMQ hostname on the Docker network |
| `RABBITMQ_PORT` | `5672` | RabbitMQ AMQP port |
| `RABBITMQ_USER` | Required | RabbitMQ username |
| `RABBITMQ_PASSWORD` | Required | RabbitMQ password |
| `RABBITMQ_CONNECTION_TIMEOUT_SECONDS` | `2` | Connection timeout |
| `RABBITMQ_PUBLISHER_CONFIRM_TIMEOUT_SECONDS` | `5` | Publisher-confirm timeout |
| `ORDER_INPUT_EXCHANGE` | `orders.input.exchange` | Input exchange |
| `ORDER_INPUT_ROUTING_KEY` | `orders.input` | Input routing key |
| `ORDER_GENERATOR_INTERVAL_SECONDS` | `5` | Delay between successfully submitted orders |
| `ORDER_GENERATOR_RETRY_INITIAL_DELAY_SECONDS` | `1` | Initial retry backoff |
| `ORDER_GENERATOR_RETRY_MAX_DELAY_SECONDS` | `30` | Maximum retry backoff |

Retry delays double after each failed or unroutable attempt, capped at the configured maximum. The generator keeps retrying the same serialized order and UUID, and does not generate another order while that publication is pending. An unconfirmed order is held in memory, not persisted across process restarts.

“Order Submitted” means RabbitMQ positively confirmed the publication and did not return it as unroutable. It confirms broker acceptance and routing only; it does not mean the Router or an Order Service processed the order.
