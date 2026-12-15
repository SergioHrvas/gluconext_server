[English](README.md) · [Español](README.es.md)

# glucose-processor

Microservicio que **consume eventos de glucosa cruda** desde RabbitMQ, los **normaliza/persiste** en PostgreSQL y publica el evento de **glucosa procesada** para etapas downstream.

## Que hace

1. Escucha RabbitMQ en la cola `glucose_processing_queue` (routing key esperada `com.gluconext.glucose`).
2. Valida cada mensaje entrante (`GlucoseMessageDto`) y transforma `payload.value` / `payload.unit` a modelo de dominio.
3. Persiste el registro en PostgreSQL.
4. Si la persistencia fue exitosa, publica un evento procesado en `gluconext.events` con routing key `com.gluconext.glucose.processed`. 
5. Expone API para consulta historica de datos procesados.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| PostgreSQL | Persistencia y consultas de glucosa procesada. |
| RabbitMQ | Consumo de glucosa cruda y publicacion de glucosa procesada. |
| FastAPI/Uvicorn | API HTTP y ciclo de vida del servicio. |
| SQLAlchemy 2 + psycopg2 | Acceso a datos relacional. |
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
| `QUEUE_NAME` | Cola de consumo (default: `glucose_processing_queue`) |
| `ROUTING_KEY_INCOMING` | Routing key de entrada (default: `com.gluconext.glucose`) |
| `ROUTING_KEY_OUTGOING` | Routing key de salida (default: `com.gluconext.glucose.processed`) |

## Ejecucion local

```bash
cd processors/glucose-processor
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Servidor HTTP por defecto: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-processor .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  glucose-processor
```

## Comportamiento ante fallos

- Mensaje invalido (`ValidationError`): `nack` sin requeue.
- Error de persistencia (`GlucoseStoreUnavailable`): `nack` sin requeue.
- Error RabbitMQ (`MessagingUnavailable` / `AMQPError`): espera 5 segundos y reconecta.
- Error inesperado en loop principal: se registra y se relanza.

## API HTTP

- `POST /api/data`: consulta registros de glucosa procesada por criterios.

## Formato de mensajes

### Mensaje de entrada

- Campos relevantes: `patient_id`, `study_id`, `measured_at`, `payload.value`, `payload.unit`.

### Mensaje publicado

- Se publica `glucose_record` en JSON.
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.glucose.processed`.

## Estructura del codigo (hexagonal)

| Capa | Contenido |
|------|-----------|
| `src/domain` | Modelos, repositorios y excepciones de dominio. |
| `src/application` | DTOs, mapeadores, servicios y casos de uso. |
| `src/infrastructure/adapter/entry` | DTOs/mappers/routers FastAPI. |
| `src/infrastructure/adapter/out` | Config, persistencia SQLAlchemy y RabbitMQ. |
| `src/infrastructure/scheduler` | Consumo continuo de eventos RabbitMQ. |
