[English](README.md) · [Español](README.es.md)

# glucose-processor

Microservice that **consumes raw glucose events** from RabbitMQ, **normalizes/persists** them in PostgreSQL, and publishes the **processed glucose** event for downstream stages.

## What it does

1. Listens to RabbitMQ on the `glucose_processing_queue` queue (expected routing key `com.gluconext.glucose`).
2. Validates each incoming message (`GlucoseMessageDto`) and maps `payload.value` / `payload.unit` to the domain model.
3. Persists the record in PostgreSQL.
4. If persistence succeeds, publishes a processed event to `gluconext.events` with routing key `com.gluconext.glucose.processed`.
5. Provides an API to retrieve historical processed data.

## Connections and stack

| Component | Usage |
|------------|-----|
| PostgreSQL | Processed glucose persistence and queries. |
| RabbitMQ | Consumption of raw glucose and publication of processed glucose. |
| FastAPI/Uvicorn | HTTP API and service lifecycle. |
| SQLAlchemy 2 + psycopg2 | Relational data access. |
| Pika | AMQP integration. |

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
| `QUEUE_NAME` | Consumer queue (default: `glucose_processing_queue`) |
| `ROUTING_KEY_INCOMING` | Incoming routing key (default: `com.gluconext.glucose`) |
| `ROUTING_KEY_OUTGOING` | Outgoing routing key (default: `com.gluconext.glucose.processed`) |

## Local execution

```bash
cd processors/glucose-processor
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Default HTTP server: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-processor .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  glucose-processor
```

## Failure behavior

- Invalid message (`ValidationError`): `nack` without requeue.
- Persistence error (`GlucoseStoreUnavailable`): `nack` without requeue.
- RabbitMQ error (`MessagingUnavailable` / `AMQPError`): waits 5 seconds and reconnects.
- Unexpected error in the main loop: is logged and re-raised.

## HTTP API

- `POST /api/data`: queries processed glucose records by criteria.

## Message format

### Input message

- Relevant fields: `patient_id`, `study_id`, `measured_at`, `payload.value`, `payload.unit`.

### Published message

- Publishes `glucose_record` as JSON.
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.glucose.processed`.

## Code structure (hexagonal)

| Layer | Contents |
|------|-----------|
| `src/domain` | Domain models, repositories, and exceptions. |
| `src/application` | DTOs, mappers, services, and use cases. |
| `src/infrastructure/adapter/entry` | FastAPI DTOs/mappers/routers. |
| `src/infrastructure/adapter/out` | Configuration, SQLAlchemy persistence, and RabbitMQ. |
| `src/infrastructure/scheduler` | Continuous consumption of RabbitMQ events. |
