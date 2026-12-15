[English](README.md) · [Español](README.es.md)

# glucose-weight-linear-analytics

Microservicio de analitica que **consume glucosa procesada/redondeada**, consulta una ventana reciente de datos y calcula una **prediccion lineal ponderada** para publicar y persistir resultados.

## Que hace

1. Escucha RabbitMQ en `analytics_queue` (routing key entrante `com.gluconext.glucose_rounded.processed`).
2. Consulta al Data API Composer los datos de glucosa de las ultimas 2 horas para `study_id` y `patient_id`.
3. Si hay al menos 8 lecturas, toma las 8 mas recientes y ejecuta `predict_linear_glucose`, un modelo lineal ponderado entrenado con datos de glucosa.
4. Persiste el analitico con `predicted_at = now + 30 minutos`.
5. Publica evento analitico en RabbitMQ con routing key `com.gluconext.prediction_analytics`.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| RabbitMQ | Consumo de glucosa procesada y publicacion de analiticos. |
| PostgreSQL | Persistencia/consulta de analiticos. |
| Data API Composer (HTTP) | Fuente de datos historicos para prediccion. |
| FastAPI/Uvicorn | API HTTP y ciclo de vida del proceso. |
| SQLAlchemy 2 + psycopg2 | Persistencia relacional. |
| Pika + httpx | Integracion AMQP y HTTP. |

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
| `QUEUE_NAME` | Cola de consumo (default: `analytics_queue`) |
| `ROUTING_KEY_INCOMING` | Routing key de entrada (default: `com.gluconext.glucose_rounded.processed`) |
| `ROUTING_KEY_OUTGOING` | Routing key de salida (default: `com.gluconext.prediction_analytics`) |

### Data API Composer

| Variable | Descripcion |
|----------|-------------|
| `DATA_API_COMPOSER_HOST` | Host de API externa de datos |
| `DATA_API_COMPOSER_PORT` | Puerto de API externa |
| `API_TIMEOUT_SECONDS` | Timeout HTTP (default: `10.0`) |

## Ejecucion local

```bash
cd analytics/glucose-weight-linear-analytics
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...
export DATA_API_COMPOSER_HOST=... DATA_API_COMPOSER_PORT=...

python src/main.py
```

Servidor HTTP por defecto: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-weight-linear-analytics .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  -e DATA_API_COMPOSER_HOST=... -e DATA_API_COMPOSER_PORT=... \
  glucose-weight-linear-analytics
```

## Comportamiento ante fallos

- Mensaje invalido (`ValidationError`): `nack` sin requeue.
- Menos de 8 lecturas en ventana: no publica ni persiste.
- Insercion no realizada (duplicado u otra condicion de repositorio): no publica y deja traza informativa.
- Error de persistencia (`AnalyticsStoreUnavailable`): `nack` sin requeue.
- Error RabbitMQ (`MessagingUnavailable` / `AMQPError`): espera 5 segundos y reconecta.
- Error inesperado en loop principal: se registra y se relanza.

## API HTTP

- `POST /api/analytics-queries`: consulta analiticos (`404` si no hay datos).

## Formato de mensajes

### Mensaje de entrada

- Campos: `patient_id`, `study_id`.

### Mensaje publicado

- JSON con: `analytic_id`, `study_id`, `patient_id`, `predicted_value`, `predicted_at`, `analytics_type`.
- Exchange: `gluconext.events`.
- Routing key: `com.gluconext.prediction_analytics`.

## Estructura del codigo (hexagonal)

| Capa | Contenido |
|------|-----------|
| `src/domain` | Modelo lineal, modelos de dominio y contratos. |
| `src/application` | Servicio de prediccion y casos de uso. |
| `src/infrastructure/adapter/entry` | Endpoints FastAPI de consulta. |
| `src/infrastructure/adapter/out/http` | Integracion HTTP con Data API Composer. |
| `src/infrastructure/adapter/out/persistence` | Persistencia SQLAlchemy de analiticos. |
| `src/infrastructure/adapter/out/rabbit` | Publicacion/consumo RabbitMQ. |
