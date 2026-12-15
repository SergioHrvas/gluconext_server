[English](README.md) · [Español](README.es.md)

# carp-mirroring

Microservice that **synchronizes data stream sequences from CARP** (PostgreSQL) to a **mirroring store** and publishes **measurement events** to **RabbitMQ**. The process is triggered reactively when the CARP database reports changes in the `data_stream_sequence` table.

## What it does

1. **Listens** on the PostgreSQL channel `data_stream_sequence_changes` (via `LISTEN` / `NOTIFY`) on the CARP database.
2. After each notification (or timeout of the waiting `select`), **reads new rows in batches** from `data_stream_sequence` with an `id` greater than the last processed one.
3. Extracts entries in `measurements[]` from each row's JSON `snapshot`, builds domain objects, and **publishes** JSON messages to a **topic** RabbitMQ exchange (routing key = normalized `data_type`; `unknown` values in the extractor are omitted).
4. **Persists** the processed sequences in the mirroring database (mirrored sequences table, with `ON CONFLICT DO NOTHING` on `sequence_id`) to avoid reprocessing or duplicates.

This makes mirroring a **near-real-time bridge** between the CARP operational store and downstream consumers (queues/processors), without aggressive constant polling of the entire table.

![Mirroring sequence diagram](./doc/diagram.png)

## PostgreSQL requirements (CARP)

Infrastructure that emits `NOTIFY` on the channel expected by the service must exist:

- Channel: **`data_stream_sequence_changes`** (the code executes `LISTEN data_stream_sequence_changes`).
- The relevant source table is **`data_stream_sequence`**; triggers or application logic that insert/update rows must send a `NOTIFY` consistent with this channel so the scheduler wakes up.

Without this, the process remains alive but only reacts to periodic waiting timeouts, not immediately to each change.

## Connections and stack

| Component | Use |
|------------|-----|
| **PostgreSQL CARP** | `LISTEN`, reads from `data_stream_sequence` (joins with stream and participation entities for `study_id` / snapshot). |
| **PostgreSQL mirroring** | Checkpoint: latest `sequence_id` and copy of mirrored sequences. |
| **RabbitMQ** | Durable publishing (`delivery_mode=2`) to a configurable exchange (default topic `gluconext.events`). |

Implementation: **SQLAlchemy 2** (separate engines for CARP and mirroring), **psycopg2** for the `LISTEN` session, **Pika** for AMQP.

## Environment variables

The `CarpDatabaseConfig`, `MirroringDatabaseConfig`, and `RabbitMQConfig` classes (pydantic-settings / `BaseSettings`) read environment variables using uppercase field names (the usual convention).

### CARP database (source)

| Variable | Description |
|----------|-------------|
| `DB_USER` | User |
| `DB_PASSWORD` | Password |
| `DB_HOST` | Host |
| `DB_PORT` | Port |
| `DB_NAME` | Database name |

### Mirroring database (state / copy)

| Variable | Description |
|----------|-------------|
| `MIRRORING_DB_HOST` | Host |
| `MIRRORING_DB_PORT` | Port (default `5432`) |
| `MIRRORING_DB_NAME` | Database (default `mirroring`) |
| `MIRRORING_DB_USER` | User |
| `MIRRORING_DB_PASSWORD` | Password |

### RabbitMQ

| Variable | Description |
|----------|-------------|
| `RABBIT_HOST` | Broker host |
| `RABBIT_PORT` | AMQP port |
| `RABBIT_USER` | User |
| `RABBIT_PASSWORD` | Password |
| `EXCHANGE_NAME` | Topic exchange name (default `gluconext.events`) |

## Local execution

```bash
cd carp-mirroring
pip install -r requirements.txt
export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export MIRRORING_DB_HOST=... MIRRORING_DB_USER=... MIRRORING_DB_PASSWORD=...
export RABBIT_HOST=... RABBIT_USER=... RABBIT_PASSWORD=...
python src/main.py
```

## Docker

The `Dockerfile` installs dependencies, copies `src/`, and starts `python src/main.py`. The **healthcheck** checks connectivity only to the **mirroring database** using the `MIRRORING_DB_*` variables.

Build and example run (adjust variables):

```bash
docker build -t carp-mirroring .
docker run --rm -e DB_USER=... -e DB_PASSWORD=... ... carp-mirroring
```

## Failure behavior

In the main loop:

- **CARP / LISTEN** (`SourcePostgresUnavailable`): the listening connection is closed, wait 5 s, and retry.
- **SQLAlchemy / mirroring or CARP read** (`MirroringStoreUnavailable`): wait 5 s.
- **RabbitMQ** (`MessagingUnavailable`) or other encapsulated infrastructure errors (`MirrorInfrastructureError`): log and wait 5 s.
- Unclassified errors: they are logged and **re-raised** (not masked).

On exit, the RabbitMQ channel provider and SQLAlchemy engine pools are closed.

## Published message format

Each measurement is serialized to JSON with fields such as:

- `event_type`: `"MEASUREMENT_RECORDED"`
- `data_type`, `patient_id`, `study_id`, `measured_at`, `source_id` (source sequence id)
- `event_id`: deterministic SHA-256 hash based on `source_id`, `measured_at`, and `data_type`
- `payload`: measurement data dictionary (as in the snapshot)

The **routing key** is the lowercase `data_type`; if missing, `unknown` is used.

## Code structure (hexagonal)

| Layer | Contents |
|------|-----------|
| **`mirroring/domain/model`** | `DataSequence`, `Measurement`, and other domain models. |
| **`mirroring/domain/repository`** | `IDataSequenceRepository` and `IMirroringRepository` contracts (reading CARP sequences and mirroring state/copy). |
| **`mirroring/domain/services`** | Pure domain logic, e.g. `MeasurementExtractorService` (snapshot → measurements). |
| **`mirroring/domain/exceptions`** | Domain errors used by the scheduler for retries and logging. |
| **`mirroring/application/use_cases`** | `ExecuteMirrorDataUseCase`: orchestrates repositories, extracts measurements, and delegates publishing. |
| **`mirroring/application/services`** | `MeasurementEventPublisherService`: application contract for publishing a list of `Measurement` (implemented in infrastructure). |
| **`mirroring/infrastructure/adapter/out/repository`** | `PostgresDataSequenceRepository`, `PostgresMirroringRepository` (SQLAlchemy on CARP and mirroring DB). |
| **`mirroring/infrastructure/adapter/out/services`** | `RabbitMeasurementEventPublishService`: RabbitMQ implementation of the measurement publisher. |
| **`mirroring/infrastructure/adapter/out/rabbitmq`** | `rabbit_connection` (`connect`: opens `BlockingConnection`, channel with `confirm_delivery`, retries); `rabbit_channel_provider` (`RabbitChannelProvider`: maintains connection/channel and reconnects on closure). |
| **`mirroring/infrastructure/adapter/out`** | Also: `config/` (`carp_database_config`, `mirroring_database_config`, `rabbitmq_config`), `entity/`, `mapper/`. |
| **`mirroring/infrastructure/scheduler`** | `scheduler.run_mirroring()`: assembles config, engines, repositories, publisher, and main loop; `postgres_notify` for the psycopg2 connection, `LISTEN`, and waiting with `select`. |

The entry point is `src/main.py`, which invokes `run_mirroring()`.

For the SQL joins against the carp database, see `mirroring/infrastructure/adapter/out/repository/postgres_data_sequence_repository.py`; the ORM schema is in `mirroring/infrastructure/adapter/out/entity/`.
