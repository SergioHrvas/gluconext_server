[English](README.md) · [Español](README.es.md)

# glucose-rounded-processor

Microservice that **consumes glucose events**, rounds the timestamp to 15-minute intervals, **persists** the result, and publishes **processed rounded glucose** events.

## What it does

1. Listens to RabbitMQ on the `glucose_rounded_processing_queue` queue (expected routing key `com.gluconext.glucose`).
2. Validates each message and maps `payload.value` / `payload.unit` to the domain model.
3. Calculates `measured_at_rounded` by rounding to the nearest quarter hour.
4 Persists the record in PostgreSQL and publishes a processed event with routing key `com.gluconext.glucose_rounded.processed`.

## Connections and stack

| Component | Usage |
|------------|-----|
| PostgreSQL | Rounded glucose persistence and retrieval. |
| RabbitMQ | Consumption of glucose and publication of processed rounded glucose. |
| FastAPI/Uvicorn | HTTP API and lifecycle management. |
| SQLAlchemy 2 + psycopg2 | Relational persistence. |
| Pika | AMQP client. |

## Environment variables

### Database

| Variable | Description |
|----------|-------------|
| `DB_USER` | PostgreSQL user |
| `DB_PASSWORD` | PostgreSQL password |
| `DB_HOST` | PostgreSQL host |
| `DB_PORT` | PostgreSQL port |
| `DB_NAME` | Database name |

### RabbitMQ

| Variable | Description |
|----------|-------------|
| `RABBIT_HOST` | Broker host |
| `RABBIT_PORT` | AMQP port |
| `RABBIT_USER` | RabbitMQ user |
| `RABBIT_PASSWORD` | RabbitMQ password |
| `EXCHANGE_NAME` | Exchange topic (default: `gluconext.events`) |
| `QUEUE_NAME` | Consumer queue (default: `glucose_rounded_processing_queue`) |
| `ROUTING_KEY_INCOMING` | Incoming routing key (default: `com.gluconext.glucose`) |
| `ROUTING_KEY_OUTGOING` | Outgoing routing key (default: `com.gluconext.glucose_rounded.processed`) |

## Local execution

```bash
cd processors/glucose-rounded-processor
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Default HTTP server: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-rounded-processor .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  glucose-rounded-processor
```

## Failure behavior

- Invalid message (`ValidationError`): `nack` without requeue.
- Persistence error (`GlucoseRoundedStoreUnavailable`): `nack` without requeue.
- RabbitMQ error (`MessagingUnavailable` / `AMQPError`): waits 5 seconds and reconnects.
- Unexpected error in the main loop: is logged and re-raised.

## HTTP API

- `POST /api/data`: queries processed rounded glucose records by criteria.

## Message format

### Input message

- Relevant fields: `patient_id`, `study_id`, `measured_at`, `payload.value`, `payload.unit`.

### Published message

- Publishes `glucose_record` as JSON
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.glucose_rounded.processed`.

## Code structure (hexagonal)

| Layer | Contents |
|------|-----------|
| `src/domain` | Models, repositories, utilities, and exceptions. |
| `src/application` | DTOs, mappers, services, and use cases. |
| `src/infrastructure/adapter/entry` | FastAPI query endpoints. |
| `src/infrastructure/adapter/out` | Configuration, SQLAlchemy repository, and RabbitMQ. |
| `src/infrastructure/scheduler` | RabbitMQ consumption loop with retries. |
