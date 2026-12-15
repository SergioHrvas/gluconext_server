[English](README.md) · [Español](README.es.md)

# glucose-mean-analytics

Analytics microservice that **consumes processed/rounded glucose**, retrieves a recent data window from Data API Composer, calculates a **mean-based prediction**, persists it, and publishes an analytics event.

## What it does

1. Listens to RabbitMQ on `analytics_glucose_mean_queue` (incoming routing key `com.gluconext.glucose_rounded.processed`).
2. Takes `study_id` and `patient_id` from the message and queries Data API Composer for the last 2 hours of data.
3. If there are at least 8 readings, uses the 8 most recent and calculates the mean of `glucose_value`.
4. Sets `predicted_at` to `now + 30 minutes`, persists the analytics record in PostgreSQL, and publishes an event to RabbitMQ.
5. Provides an HTTP API to retrieve analytics history.

## Connections and stack

| Component | Usage |
|------------|-----|
| RabbitMQ | Consumption of processed events and publication of analytics events. |
| PostgreSQL | Analytics persistence/retrieval. |
| Data API Composer (HTTP) | Source of glucose series for the calculation. |
| FastAPI/Uvicorn | HTTP API and lifecycle. |
| SQLAlchemy 2 + psycopg2 | Relational persistence. |
| Pika + httpx | AMQP and external HTTP integration. |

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
| `QUEUE_NAME` | Consumer queue (default: `analytics_glucose_mean_queue`) |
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
cd analytics/glucose-mean-analytics
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...
export DATA_API_COMPOSER_HOST=... DATA_API_COMPOSER_PORT=...

python src/main.py
```

Default HTTP server: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-mean-analytics .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  -e DATA_API_COMPOSER_HOST=... -e DATA_API_COMPOSER_PORT=... \
  glucose-mean-analytics
```

## Failure behavior

- Invalid message (`ValidationError`): `nack` without requeue.
- Fewer than 8 readings in the window: does not publish or persist (controlled exit).
- Persistence error (`AnalyticsStoreUnavailable`): `nack` without requeue.
- RabbitMQ error (`MessagingUnavailable` / `AMQPError`): waits 5 seconds and reconnects.
- Unexpected error in the main loop: is logged and re-raised.

## HTTP API

- `POST /api/analytics-queries`: queries analytics by criteria (`404` if no data is found).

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
| `src/domain` | Analytics models, contracts, and exceptions. |
| `src/application` | Prediction services and use cases. |
| `src/infrastructure/adapter/entry` | FastAPI query endpoints. |
| `src/infrastructure/adapter/out/http` | Data API Composer client. |
| `src/infrastructure/adapter/out/persistence` | SQLAlchemy repository for analytics. |
| `src/infrastructure/adapter/out/rabbit` | RabbitMQ consumption/publication. |
