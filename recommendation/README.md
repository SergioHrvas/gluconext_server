[English](README.md) · [Español](README.es.md)

# recommendation

Microservice that **consumes analytics events** and generates text recommendations based on predicted glucose thresholds, storing them in PostgreSQL for later retrieval.

## What it does

1. Listens to RabbitMQ on `recommendation_queue` (incoming routing key `com.gluconext.analytics`).
2. Validates the message (`study_id`, `patient_id`, `predicted_value`, `analytic_id`).
3. Generates a recommendation according to these thresholds:
   - `< 70`: low-glucose recommendation.
   - `> 180`: high-glucose recommendation.
3. Persists the recommendation in PostgreSQL.
4. Provides an API to retrieve recommendations (latest or historical) and a health endpoint.

## Connections and stack

| Component | Usage |
|------------|-----|
| RabbitMQ | Consumption of analytics events. |
| PostgreSQL | Recommendation persistence and retrieval. |
| FastAPI/Uvicorn | HTTP API and application lifecycle. |
| SQLAlchemy 2 + psycopg2 | Relational persistence. |
| Pika | AMQP client for queue consumption. |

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
| `QUEUE_NAME` | Consumer queue (default: `recommendation_queue`) |
| `ROUTING_KEY_INCOMING` | Incoming routing key (default: `com.gluconext.analytics`) |

## Local execution

```bash
cd recommendation
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Default HTTP server: `http://0.0.0.0:6011`.

## Docker

```bash
docker build -t recommendation .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  recommendation
```

## Failure behavior

- Invalid message (`ValidationError`): `nack` without requeue.
- Persistence error (`RecommendationStoreUnavailable`): `nack` without requeue.
- RabbitMQ error (`MessagingUnavailable` / `AMQPError`): waits 5 seconds and reconnects.
- Unexpected error in the main loop: is logged and re-raised.

## HTTP API

- `POST /api/recommendations-queries/latest`: returns the most recent recommendation (`404` if none exists).
- `POST /api/recommendations-queries`: returns historical results (`404` if no data is found).

## Message format

### Input message

- Fields: `study_id`, `patient_id`, `predicted_value`, `analytic_id`.

### Persisted message

- Stores a `RecommendationRecord` with `recommendation_text` calculated from `predicted_value`.

## Code structure (hexagonal)

| Layer | Contents |
|------|-----------|
| `src/domain` | Recommendation model, contracts, and exceptions. |
| `src/application` | Business service and processing use cases. |
| `src/infrastructure/adapter/entry` | FastAPI query endpoints. |
| `src/infrastructure/adapter/out/persistence` | SQLAlchemy recommendation repository. |
| `src/infrastructure/adapter/out/rabbit` | RabbitMQ consumer connection. |
| `src/infrastructure/scheduler` | Consumption loop and retries. |
