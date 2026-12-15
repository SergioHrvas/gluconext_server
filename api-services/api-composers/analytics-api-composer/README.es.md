[English](README.md) · [Español](README.es.md)

# analytics-api-composer

Servicio Spring Boot que agrega resultados de analytics provenientes de multiples microservicios en una sola respuesta.

## Stack

- Java 17
- Spring Boot 4
- Maven Wrapper (`./mvnw`)

## Endpoint principal

- Metodo: `POST`
- Path: `/api/analytics-queries`
- Puerto HTTP: **`ANALYTICS_API_COMPOSER_PORT`** (`server.port=${ANALYTICS_API_COMPOSER_PORT}`). En el stack del monorepo suele ser **6020**.

### Request

```json
{
  "patientId": "patient-001",
  "studyId": "study-001",
  "startDate": "2026-04-01T00:00:00",
  "endDate": "2026-04-02T00:00:00",
  "analyticsTypes": ["glucose_mean", "glucose_trend"]
}
```

Campos:

- `patientId`: identificador del paciente.
- `studyId`: identificador del estudio.
- `startDate` y `endDate`: rango temporal (ISO-8601).
- `analyticsTypes`: analytics a consultar. Si se omite, se interpreta como `all`.

Tipos configurados por defecto:

- `glucose_mean`
- `glucose_weight_linear`
- `glucose_trend`

### Response

```json
{
  "analytics": [
    {
      "type": "glucose_mean",
      "value": 123.4,
      "from": "2026-04-01T00:00:00",
      "to": "2026-04-02T00:00:00"
    }
  ]
}
```

`analytics` contiene la union de resultados devueltos por los microservicios seleccionados.

## Manejo de errores

- Si un processor individual falla, el servicio intenta continuar con el resto.
- Si todos fallan y no hay datos, retorna `analytics: []`.
- Si un processor responde `404`, se ignora y continua el flujo.

## Configuracion de processors

Archivo: `src/main/resources/application.properties`

Propiedades base:

- `apianalytics.processors[n].datatype`
- `apianalytics.processors[n].baseurl`
- `apianalytics.processors[n].datapath`

Ejemplo:

```properties
apianalytics.processors[0].datatype=glucose_mean
apianalytics.processors[0].baseurl=http://glucose-mean-analytics:6010
apianalytics.processors[0].datapath=/api/analytics-queries
```

## Ejecucion local

```bash
export ANALYTICS_API_COMPOSER_PORT=6020
./mvnw spring-boot:run
```

## Tests

```bash
./mvnw test
```

## Uso con Docker Compose del monorepo

Ver `data-api-composer`: usar `./deployment.sh` desde `infrastructure/` o el mismo patrón `docker compose --profile "${PROFILE}" -p "gluconext-${PROFILE}" up -d analytics-api-composer`. El servicio recibe `ANALYTICS_API_COMPOSER_PORT` desde el compose.
