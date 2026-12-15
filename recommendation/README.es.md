[English](README.md) · [Español](README.es.md)

# recommendation

Microservicio que **consume eventos analiticos** y genera recomendaciones de texto segun umbrales de glucosa predicha, almacenandolas en PostgreSQL para consulta posterior.

## Que hace

1. Escucha RabbitMQ en `recommendation_queue` (routing key entrante `com.gluconext.analytics`).
2. Valida el mensaje (`study_id`, `patient_id`, `predicted_value`, `analytic_id`).
3. Genera recomendacion segun umbrales:
   - `< 70`: recomendacion de glucosa baja.
   - `> 180`: recomendacion de glucosa alta.
3. Persiste la recomendacion en PostgreSQL.
4. Expone API para consultar recomendaciones (ultima o historico) y endpoint de salud.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| RabbitMQ | Consumo de eventos analiticos. |
| PostgreSQL | Persistencia y consulta de recomendaciones. |
| FastAPI/Uvicorn | API HTTP y lifecycle de la app. |
| SQLAlchemy 2 + psycopg2 | Persistencia relacional. |
| Pika | Cliente AMQP para consumo de cola. |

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
| `QUEUE_NAME` | Cola de consumo (default: `recommendation_queue`) |
| `ROUTING_KEY_INCOMING` | Routing key de entrada (default: `com.gluconext.analytics`) |

## Ejecucion local

```bash
cd recommendation
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...

python src/main.py
```

Servidor HTTP por defecto: `http://0.0.0.0:6011`.

## Docker

```bash
docker build -t recommendation .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  recommendation
```

## Comportamiento ante fallos

- Mensaje invalido (`ValidationError`): `nack` sin requeue.
- Error de persistencia (`RecommendationStoreUnavailable`): `nack` sin requeue.
- Error RabbitMQ (`MessagingUnavailable` / `AMQPError`): espera 5 segundos y reconecta.
- Error inesperado en loop principal: se registra y se relanza.

## API HTTP

- `POST /api/recommendations-queries/latest`: devuelve la recomendacion mas reciente (`404` si no existe).
- `POST /api/recommendations-queries`: devuelve listado historico (`404` si no hay datos).

## Formato de mensajes

### Mensaje de entrada

- Campos: `study_id`, `patient_id`, `predicted_value`, `analytic_id`.

### Mensaje persistido

- Se guarda un `RecommendationRecord` con `recommendation_text` calculado a partir de `predicted_value`.

## Estructura del codigo (hexagonal)

| Capa | Contenido |
|------|-----------|
| `src/domain` | Modelo de recomendacion, contratos y excepciones. |
| `src/application` | Servicio de negocio y casos de uso de procesamiento. |
| `src/infrastructure/adapter/entry` | Endpoints FastAPI de consulta. |
| `src/infrastructure/adapter/out/persistence` | Repositorio SQLAlchemy de recomendaciones. |
| `src/infrastructure/adapter/out/rabbit` | Conexion de consumo RabbitMQ. |
| `src/infrastructure/scheduler` | Loop de consumo y reintentos. |
