[English](README.md) · [Español](README.es.md)

# glucose-rounded-processor

Microservicio que **consume eventos de glucosa**, redondea la marca temporal a intervalos de 15 minutos, **persiste** el resultado y publica eventos de **glucosa redondeada procesada**.

## Que hace

1. Escucha RabbitMQ en la cola `glucose_rounded_processing_queue` (routing key esperada `com.gluconext.glucose`).
2. Valida cada mensaje y transforma `payload.value` / `payload.unit` al modelo de dominio.
3. Calcula `measured_at_rounded` al cuarto de hora mas cercano.
4 Persiste el registro en PostgreSQL y publica evento procesado con routing key `com.gluconext.glucose_rounded.processed`.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| PostgreSQL | Persistencia y consulta de glucosa redondeada. |
| RabbitMQ | Consumo de glucosa y publicacion de glucosa redondeada procesada. |
| FastAPI/Uvicorn | API HTTP y gestion del ciclo de vida. |
| SQLAlchemy 2 + psycopg2 | Persistencia relacional. |
| Pika | Cliente AMQP. |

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
| `QUEUE_NAME` | Cola de consumo (default: `glucose_rounded_processing_queue`) |
| `ROUTING_KEY_INCOMING` | Routing key de entrada (default: `com.gluconext.glucose`) |
| `ROUTING_KEY_OUTGOING` | Routing key de salida (default: `com.gluconext.glucose_rounded.processed`) |

## Ejecucion local

```bash
cd processors/glucose-rounded-processor
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Servidor HTTP por defecto: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-rounded-processor .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  glucose-rounded-processor
```

## Comportamiento ante fallos

- Mensaje invalido (`ValidationError`): `nack` sin requeue.
- Error de persistencia (`GlucoseRoundedStoreUnavailable`): `nack` sin requeue.
- Error RabbitMQ (`MessagingUnavailable` / `AMQPError`): espera 5 segundos y reconecta.
- Error inesperado en loop principal: se registra y se relanza.

## API HTTP

- `POST /api/data`: consulta registros de glucosa redondeada procesada por criterios.

## Formato de mensajes

### Mensaje de entrada

- Campos relevantes: `patient_id`, `study_id`, `measured_at`, `payload.value`, `payload.unit`.

### Mensaje publicado

- Se publica `glucose_record` en JSON
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.glucose_rounded.processed`.

## Estructura del codigo (hexagonal)

| Capa | Contenido |
|------|-----------|
| `src/domain` | Modelos, repositorios, utilidades y excepciones. |
| `src/application` | DTOs, mapeadores, servicios y casos de uso. |
| `src/infrastructure/adapter/entry` | Endpoints FastAPI de consulta. |
| `src/infrastructure/adapter/out` | Config, repositorio SQLAlchemy y RabbitMQ. |
| `src/infrastructure/scheduler` | Bucle de consumo RabbitMQ con reintentos. |
