[English](README.md) · [Español](README.es.md)

# glucose-weight-linear-analytics

Analytics microservice that **consumes processed/rounded glucose**, queries a recent data window, and calculates a **weighted linear prediction** to publish and persist results.

## What it does

1. Listens to RabbitMQ on `analytics_queue` (incoming routing key `com.gluconext.glucose_rounded.processed`).
2. Queries Data API Composer for glucose data from the last 2 hours for `study_id` and `patient_id`.
3. If there are at least 8 readings, takes the 8 most recent and runs `predict_linear_glucose`, a weighted linear model trained on glucose data.
4. Persists the analytics record with `predicted_at = now + 30 minutes`.
5. Publishes an analytics event to RabbitMQ with routing key `com.gluconext.prediction_analytics`.

## Connections and stack

| Component | Usage |
|------------|-----|
| RabbitMQ | Consumption of processed glucose and publication of analytics. |
| PostgreSQL | Analytics persistence/retrieval. |
| Data API Composer (HTTP) | Source of historical data for prediction. |
| FastAPI/Uvicorn | HTTP API and process lifecycle. |
| SQLAlchemy 2 + psycopg2 | Relational persistence. |
| Pika + httpx | AMQP and HTTP integration. |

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
| `QUEUE_NAME` | Consumer queue (default: `analytics_queue`) |
| `ROUTING_KEY_INCOMING` | Incoming routing key (default: `com.gluconext.glucose_rounded.processed`) |
| `ROUTING_KEY_OUTGOING` | Outgoing routing key (default: `com.gluconext.prediction_analytics`) |

### Data API Composer

| Variable | Description |
|----------|-------------|
| `DATA_API_COMPOSER_HOST` | External data API host |
| `DATA_API_COMPOSER_PORT` | External API port |
| `API_TIMEOUT_SECONDS` | HTTP timeout (default: `10.0`) |

## Local execution

```bash
cd analytics/glucose-weight-linear-analytics
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...
export DATA_API_COMPOSER_HOST=... DATA_API_COMPOSER_PORT=...

python src/main.py
```

Default HTTP server: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-weight-linear-analytics .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  -e DATA_API_COMPOSER_HOST=... -e DATA_API_COMPOSER_PORT=... \
  glucose-weight-linear-analytics
```

## Failure behavior

- Invalid message (`ValidationError`): `nack` without requeue.
- Fewer than 8 readings in the window: does not publish or persist.
- Insertion not performed (duplicate or another repository condition): does not publish and logs an informational trace.
- Persistence error (`AnalyticsStoreUnavailable`): `nack` without requeue.
- RabbitMQ error (`MessagingUnavailable` / `AMQPError`): waits 5 seconds and reconnects.
- Unexpected error in the main loop: is logged and re-raised.

## HTTP API

- `POST /api/analytics-queries`: queries analytics (`404` if no data is found).

## Message format

### Input message

- Fields: `patient_id`, `study_id`.

### Published message

- JSON containing: `analytic_id`, `study_id`, `patient_id`, `predicted_value`, `predicted_at`, `analytics_type`.
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.prediction_analytics`.

## Code structure (hexagonal)

| Layer | Contents |
|------|-----------|
| `src/domain` | Linear model, domain models, and contracts. |
| `src/application` | Prediction service and use cases. |
| `src/infrastructure/adapter/entry` | FastAPI query endpoints. |
| `src/infrastructure/adapter/out/http` | HTTP integration with Data API Composer. |
| `src/infrastructure/adapter/out/persistence` | SQLAlchemy analytics persistence. |
| `src/infrastructure/adapter/out/rabbit` | RabbitMQ publication/consumption. |
