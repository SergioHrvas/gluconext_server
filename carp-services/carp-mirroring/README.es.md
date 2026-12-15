[English](README.md) · [Español](README.es.md)

# carp-mirroring

Microservicio que **sincroniza secuencias de datos del stream CARP** (PostgreSQL) hacia un **almacén de mirroring** y publica **eventos de medición** en **RabbitMQ**. El proceso se dispara de forma reactiva cuando la base CARP notifica cambios en la tabla `data_stream_sequence`.

## Qué hace

1. **Escucha** el canal PostgreSQL `data_stream_sequence_changes` (vía `LISTEN` / `NOTIFY`) sobre la base CARP.
2. Tras cada notificación (o timeout del `select` de espera), **lee en lotes** las filas nuevas de `data_stream_sequence` con `id` mayor que el último procesado.
3. Del JSON `snapshot` de cada fila extrae entradas en `measurements[]`, construye objetos de dominio y **publica** mensajes JSON en un exchange RabbitMQ de tipo **topic** (routing key = `data_type` normalizado; valores `unknown` en el extractor se omiten).
4. **Persiste** las secuencias procesadas en la base de mirroring (tabla de secuencias reflejadas, con `ON CONFLICT DO NOTHING` por `sequence_id`) para no reprocesar ni duplicar.

Así el mirroring actúa como **puente near-real-time** entre el almacén operativo CARP y consumidores downstream (colas/procesadores) sin sondeo constante agresivo a toda la tabla.

![Diagrama de secuencia Mirroring](./doc/diagram.png)

## Requisitos en PostgreSQL (CARP)

Debe existir la infraestructura que emita `NOTIFY` en el canal esperado por el servicio:

- Canal: **`data_stream_sequence_changes`** (el código ejecuta `LISTEN data_stream_sequence_changes`).
- La tabla origen relevante es **`data_stream_sequence`**; los triggers o la lógica de aplicación que inserten/actualicen filas deben enviar `NOTIFY` coherente con ese canal para que el scheduler despierte.

Sin esto el proceso seguiría vivo pero solo reaccionaría a los timeouts periódicos de espera, no a cada cambio inmediato.

## Conexiones y stack

| Componente | Uso |
|------------|-----|
| **PostgreSQL CARP** | `LISTEN`, lectura de `data_stream_sequence` (joins con entidades de stream y participación para `study_id` / snapshot). |
| **PostgreSQL mirroring** | Checkpoint: última `sequence_id` y copia de secuencias reflejadas. |
| **RabbitMQ** | Publicación durable (`delivery_mode=2`) en exchange configurable (por defecto topic `gluconext.events`). |

Implementación: **SQLAlchemy 2** (motores separados para CARP y mirroring), **psycopg2** para la sesión `LISTEN`, **Pika** para AMQP.

## Variables de entorno

Las clases `CarpDatabaseConfig`, `MirroringDatabaseConfig` y `RabbitMQConfig` (pydantic-settings / `BaseSettings`) leen variables de entorno con los nombres de campo en mayúsculas (convención habitual).

### Base CARP (origen)

| Variable | Descripción |
|----------|-------------|
| `DB_USER` | Usuario |
| `DB_PASSWORD` | Contraseña |
| `DB_HOST` | Host |
| `DB_PORT` | Puerto |
| `DB_NAME` | Nombre de la base |

### Base mirroring (estado / copia)

| Variable | Descripción |
|----------|-------------|
| `MIRRORING_DB_HOST` | Host |
| `MIRRORING_DB_PORT` | Puerto (por defecto `5432`) |
| `MIRRORING_DB_NAME` | Base (por defecto `mirroring`) |
| `MIRRORING_DB_USER` | Usuario |
| `MIRRORING_DB_PASSWORD` | Contraseña |

### RabbitMQ

| Variable | Descripción |
|----------|-------------|
| `RABBIT_HOST` | Host del broker |
| `RABBIT_PORT` | Puerto AMQP |
| `RABBIT_USER` | Usuario |
| `RABBIT_PASSWORD` | Contraseña |
| `EXCHANGE_NAME` | Nombre del exchange topic (por defecto `gluconext.events`) |

## Ejecución local

```bash
cd carp-mirroring
pip install -r requirements.txt
export DB_USER=... DB_PASSWORD=... DB_HOST=... DB_PORT=5432 DB_NAME=...
export MIRRORING_DB_HOST=... MIRRORING_DB_USER=... MIRRORING_DB_PASSWORD=...
export RABBIT_HOST=... RABBIT_USER=... RABBIT_PASSWORD=...
python src/main.py
```

## Docker

El `Dockerfile` instala dependencias, copia `src/` y arranca `python src/main.py`. El **healthcheck** comprueba conectividad solo a la **base de mirroring** con las variables `MIRRORING_DB_*`.

Construcción y ejemplo de ejecución (ajusta variables):

```bash
docker build -t carp-mirroring .
docker run --rm -e DB_USER=... -e DB_PASSWORD=... ... carp-mirroring
```

## Comportamiento ante fallos

En el bucle principal:

- **CARP / LISTEN** (`SourcePostgresUnavailable`): se cierra la conexión de escucha, se espera 5 s y se reintenta.
- **SQLAlchemy / mirroring o lectura CARP** (`MirroringStoreUnavailable`): espera 5 s.
- **RabbitMQ** (`MessagingUnavailable`) u otros errores de infraestructura encapsulados (`MirrorInfrastructureError`): log y espera 5 s.
- Errores no clasificados: se registran y **se relanzan** (no se enmascaran).

Al salir, se cierran el proveedor de canal RabbitMQ y los pools de motores SQLAlchemy.

## Formato del mensaje publicado

Cada medición se serializa a JSON con campos como:

- `event_type`: `"MEASUREMENT_RECORDED"`
- `data_type`, `patient_id`, `study_id`, `measured_at`, `source_id` (id de secuencia origen)
- `event_id`: hash SHA-256 determinista a partir de `source_id`, `measured_at` y `data_type`
- `payload`: diccionario de datos de la medición (como en el snapshot)

La **routing key** es el `data_type` en minúsculas; si faltara, se usa `unknown`.

## Estructura del código (hexagonal)

| Capa | Contenido |
|------|-----------|
| **`mirroring/domain/model`** | `DataSequence`, `Measurement` y otros modelos de dominio. |
| **`mirroring/domain/repository`** | Contratos `IDataSequenceRepository` e `IMirroringRepository` (lectura de secuencias CARP y estado/copia en mirroring). |
| **`mirroring/domain/services`** | Lógica de dominio pura, p. ej. `MeasurementExtractorService` (snapshot → mediciones). |
| **`mirroring/domain/exceptions`** | Errores de dominio usados por el scheduler para reintentos y logging. |
| **`mirroring/application/use_cases`** | `ExecuteMirrorDataUseCase`: orquesta repositorios, extrae mediciones y delega la publicación. |
| **`mirroring/application/services`** | `MeasurementEventPublisherService`: contrato de aplicación para publicar lista de `Measurement` (implementado en infraestructura). |
| **`mirroring/infrastructure/adapter/out/repository`** | `PostgresDataSequenceRepository`, `PostgresMirroringRepository` (SQLAlchemy sobre CARP y BD mirroring). |
| **`mirroring/infrastructure/adapter/out/services`** | `RabbitMeasurementEventPublishService`: implementación RabbitMQ del publicador de mediciones. |
| **`mirroring/infrastructure/adapter/out/rabbitmq`** | `rabbit_connection` (`connect`: abre `BlockingConnection`, canal con `confirm_delivery`, reintentos); `rabbit_channel_provider` (`RabbitChannelProvider`: mantiene conexión/canal y reconecta ante cierre). |
| **`mirroring/infrastructure/adapter/out`** | Además: `config/` (`carp_database_config`, `mirroring_database_config`, `rabbitmq_config`), `entity/`, `mapper/`. |
| **`mirroring/infrastructure/scheduler`** | `scheduler.run_mirroring()`: compone config, motores, repositorios, publicador y bucle principal; `postgres_notify` para conexión psycopg2, `LISTEN` y espera con `select`. |

El punto de entrada es `src/main.py`, que invoca `run_mirroring()`.

Para el SQL de joins en la base de datos de carp, revisa `mirroring/infrastructure/adapter/out/repository/postgres_data_sequence_repository.py`; el esquema ORM está en `mirroring/infrastructure/adapter/out/entity/`.
