[English](README.md) · [Español](README.es.md)

# step-processor

Microservicio que **consume eventos de pasos**, los **persiste** en PostgreSQL y publica eventos de **pasos procesados** para consumo downstream.

## Que hace

1. Escucha RabbitMQ en `step_processing_queue` (routing key esperada `dk.cachet.carp.stepcount`).
2. Valida cada mensaje (`StepMessageDto`) y mapea `payload.steps` / `payload.unit` al modelo de dominio.
3. Persiste el registro de pasos en PostgreSQL.
4. Si la insercion es exitosa, publica evento procesado con routing key `com.gluconext.step.processed`.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| PostgreSQL | Persistencia y consultas de pasos procesados. |
| RabbitMQ | Consumo de eventos entrantes y publicacion de eventos procesados. |
| FastAPI/Uvicorn | API HTTP del servicio. |
| SQLAlchemy 2 + psycopg2 | Persistencia relacional. |
| Pika | Integracion AMQP. |

## Variables de entorno

### Base de datos

| Variable | Descripcion |
|----------|-------------|
| `DB_USER` | Usuario PostgreSQL |
| `DB_PASSWORD` | Contrasena PostgreSQL |
| `DB_HOST` | Host PostgreSQL |
| `DB_PORT` | Puerto PostgreSQL |
| `DB_NAME` | Nombre de base |

### RabbitMQ

| Variable | Descripcion |
|----------|-------------|
| `RABBIT_HOST` | Host del broker |
| `RABBIT_PORT` | Puerto AMQP |
| `RABBIT_USER` | Usuario RabbitMQ |
| `RABBIT_PASSWORD` | Contrasena RabbitMQ |
| `EXCHANGE_NAME` | Exchange topic (default: `gluconext.events`) |
| `QUEUE_NAME` | Cola de consumo (default: `step_processing_queue`) |
| `ROUTING_KEY_INCOMING` | Routing key de entrada (default: `dk.cachet.carp.stepcount`) |
| `ROUTING_KEY_OUTGOING` | Routing key de salida (default: `com.gluconext.step.processed`) |

## Ejecucion local

```bash
cd processors/step-processor
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Servidor HTTP por defecto: `http://0.0.0.0:6020`.

## Docker

```bash
docker build -t step-processor .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  step-processor
```

## Comportamiento ante fallos

- Mensaje invalido (`ValidationError`): `nack` sin requeue.
- Error de persistencia (`StepStoreUnavailable`): `nack` sin requeue.
- Error RabbitMQ (`MessagingUnavailable` / `AMQPError`): espera 5 segundos y reconecta.
- Error inesperado en loop principal: se registra y se relanza.

## API HTTP

- `POST /api/data`: consulta registros de pasos procesados por criterios.

## Formato de mensajes

### Mensaje de entrada

- Campos relevantes: `patient_id`, `study_id`, `measured_at`, `payload.steps`, `payload.unit`.

### Mensaje publicado

- Se publica `step_record` en JSON.
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.step.processed`.

## Estructura del codigo (hexagonal)

| Capa | Contenido |
|------|-----------|
| `src/domain` | Modelos de pasos, contratos de repositorio y excepciones. |
| `src/application` | DTOs, mappers, servicios y casos de uso. |
| `src/infrastructure/adapter/entry` | Endpoints FastAPI y mapeo request/response. |
| `src/infrastructure/adapter/out` | Configuracion, persistencia SQLAlchemy y RabbitMQ. |
| `src/infrastructure/scheduler` | Consumo continuo de cola de pasos con reintentos. |
