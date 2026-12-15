[English](README.md) · [Español](README.es.md)

# step-processor

Microservice that **consumes step events**, **persists** them in PostgreSQL, and publishes **processed step** events for downstream consumption.

## What it does

1. Listens to RabbitMQ on `step_processing_queue` (expected routing key `dk.cachet.carp.stepcount`).
2. Validates each message (`StepMessageDto`) and maps `payload.steps` / `payload.unit` to the domain model.
3. Persists the step record in PostgreSQL.
4. If insertion succeeds, publishes a processed event with routing key `com.gluconext.step.processed`.

## Connections and stack

| Component | Usage |
|------------|-----|
| PostgreSQL | Processed step persistence and queries. |
| RabbitMQ | Consumption of incoming events and publication of processed events. |
| FastAPI/Uvicorn | Service HTTP API. |
| SQLAlchemy 2 + psycopg2 | Relational persistence. |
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
| `QUEUE_NAME` | Consumer queue (default: `step_processing_queue`) |
| `ROUTING_KEY_INCOMING` | Incoming routing key (default: `dk.cachet.carp.stepcount`) |
| `ROUTING_KEY_OUTGOING` | Outgoing routing key (default: `com.gluconext.step.processed`) |

## Local execution

```bash
cd processors/step-processor
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Default HTTP server: `http://0.0.0.0:6020`.

## Docker

```bash
docker build -t step-processor .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  step-processor
```

## Failure behavior

- Invalid message (`ValidationError`): `nack` without requeue.
- Persistence error (`StepStoreUnavailable`): `nack` without requeue.
- RabbitMQ error (`MessagingUnavailable` / `AMQPError`): waits 5 seconds and reconnects.
- Unexpected error in the main loop: is logged and re-raised.

## HTTP API

- `POST /api/data`: queries processed step records by criteria.

## Message format

### Input message

- Relevant fields: `patient_id`, `study_id`, `measured_at`, `payload.steps`, `payload.unit`.

### Published message

- Publishes `step_record` as JSON.
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.step.processed`.

## Code structure (hexagonal)

| Layer | Contents |
|------|-----------|
| `src/domain` | Step models, repository contracts, and exceptions. |
| `src/application` | DTOs, mappers, services, and use cases. |
| `src/infrastructure/adapter/entry` | FastAPI endpoints and request/response mapping. |
| `src/infrastructure/adapter/out` | Configuration, SQLAlchemy persistence, and RabbitMQ. |
| `src/infrastructure/scheduler` | Continuous step queue consumption with retries. |
