[English](README.md) · [Español](README.es.md)

# glucose-mean-analytics

Microservicio de analitica que **consume glucosa procesada/redondeada**, obtiene ventana reciente de datos desde Data API Composer, calcula una **prediccion por media**, la persiste y publica un evento analitico.

## Que hace

1. Escucha RabbitMQ en `analytics_glucose_mean_queue` (routing key entrante `com.gluconext.glucose_rounded.processed`).
2. Toma `study_id` y `patient_id` del mensaje y consulta al Data API Composer la ventana de las ultimas 2 horas.
3. Si hay al menos 8 mediciones, usa las 8 mas recientes y calcula la media de `glucose_value`.
4. Genera un `predicted_at` a `now + 30 minutos`, persiste el analitico en PostgreSQL y publica evento en RabbitMQ.
5. Expone API HTTP para consultar historico de analiticos.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| RabbitMQ | Consumo de eventos procesados y publicacion de eventos analiticos. |
| PostgreSQL | Persistencia/consulta de analiticos. |
| Data API Composer (HTTP) | Fuente de series de glucosa para el calculo. |
| FastAPI/Uvicorn | API HTTP y ciclo de vida. |
| SQLAlchemy 2 + psycopg2 | Persistencia relacional. |
| Pika + httpx | Integracion AMQP y HTTP externa. |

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
| `QUEUE_NAME` | Cola de consumo (default: `analytics_glucose_mean_queue`) |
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
cd analytics/glucose-mean-analytics
pip install -r requirements.txt

export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export RABBIT_HOST=... RABBIT_PORT=5672 RABBIT_USER=... RABBIT_PASSWORD=...
export DATA_API_COMPOSER_HOST=... DATA_API_COMPOSER_PORT=...

python src/main.py
```

Servidor HTTP por defecto: `http://0.0.0.0:6010`.

## Docker

```bash
docker build -t glucose-mean-analytics .
docker run --rm \
  -e DB_USER=... -e DB_PASSWORD=... -e DB_HOST=... -e DB_PORT=5432 -e DB_NAME=... \
  -e RABBIT_HOST=... -e RABBIT_PORT=5672 -e RABBIT_USER=... -e RABBIT_PASSWORD=... \
  -e DATA_API_COMPOSER_HOST=... -e DATA_API_COMPOSER_PORT=... \
  glucose-mean-analytics
```

## Comportamiento ante fallos

- Mensaje invalido (`ValidationError`): `nack` sin requeue.
- Menos de 8 lecturas en ventana: no publica ni persiste (salida controlada).
- Error de persistencia (`AnalyticsStoreUnavailable`): `nack` sin requeue.
- Error RabbitMQ (`MessagingUnavailable` / `AMQPError`): espera 5 segundos y reconecta.
- Error inesperado en loop principal: se registra y se relanza.

## API HTTP

- `POST /api/analytics-queries`: consulta analiticos por criterios (`404` si no hay datos).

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
| `src/domain` | Modelos analiticos, contratos y excepciones. |
| `src/application` | Servicios de prediccion y casos de uso. |
| `src/infrastructure/adapter/entry` | Endpoints FastAPI de consulta. |
| `src/infrastructure/adapter/out/http` | Cliente a Data API Composer. |
| `src/infrastructure/adapter/out/persistence` | Repositorio SQLAlchemy para analiticos. |
| `src/infrastructure/adapter/out/rabbit` | Consumo/publicacion RabbitMQ. |
