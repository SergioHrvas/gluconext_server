[English](README.md) · [Español](README.es.md)

# data-api-composer

Servicio Spring Boot que agrega datos provenientes de distintos processors y responde en un unico payload.

## Stack

- Java 17
- Spring Boot 4
- Maven Wrapper (`./mvnw`)

## Endpoint principal

- Metodo: `POST`
- Path: `/api/data-queries`
- Puerto HTTP: variable de entorno **`DATA_API_COMPOSER_PORT`** (Spring `server.port=${DATA_API_COMPOSER_PORT}`). En el stack del monorepo suele ser **6010**; al ejecutar en local exporta el puerto que uses.

### Request

```json
{
  "patientId": "patient-001",
  "studyId": "study-001",
  "startDate": "2026-04-01T00:00:00",
  "endDate": "2026-04-02T00:00:00",
  "dataTypes": ["glucose", "step"]
}
```

Campos:

- `patientId`: identificador del paciente.
- `studyId`: identificador del estudio.
- `startDate` y `endDate`: rango temporal (ISO-8601).
- `dataTypes`: tipos de datos a consultar. Puede incluir `all`.

Tipos configurados por defecto:

- `glucose`
- `step`
- `glucose_rounded`

### Response

```json
{
  "data": [
    {
      "type": "glucose",
      "timestamp": "2026-04-01T08:15:00",
      "value": 132
    },
    {
      "type": "step",
      "timestamp": "2026-04-01T08:15:00",
      "value": 24
    }
  ]
}
```

`data` contiene la concatenacion de respuestas de los processors llamados.

## Configuracion de processors

Archivo: `src/main/resources/application.properties`

Propiedades base:

- `apidata.processors[n].datatype`
- `apidata.processors[n].baseurl`
- `apidata.processors[n].datapath`

Ejemplo:

```properties
apidata.processors[0].datatype=glucose
apidata.processors[0].baseurl=http://glucose-processor:6010
apidata.processors[0].datapath=/api/data
```

## Ejecucion local

```bash
export DATA_API_COMPOSER_PORT=6010
./mvnw spring-boot:run
```

## Tests

```bash
./mvnw test
```

## Uso con Docker Compose del monorepo

El proyecto Compose usa perfil de proyecto y perfil de servicios definidos en tu `.env`. Lo habitual es usar el script que crea red y volúmenes:

```bash
cd infrastructure
./deployment.sh
```

O, si ya tienes red `carp-${PROFILE}` y variables cargadas:

```bash
docker compose --profile "${PROFILE}" -p "gluconext-${PROFILE}" up -d data-api-composer
```

El servicio recibe `DATA_API_COMPOSER_PORT` desde el compose (ver `infrastructure/docker-compose.yml`).
