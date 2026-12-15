[English](README.md) · [Español](README.es.md)

# data-api-composer

Spring Boot service that aggregates data from different processors and responds with a single payload.

## Stack

- Java 17
- Spring Boot 4
- Maven Wrapper (`./mvnw`)

## Main endpoint

- Method: `POST`
- Path: `/api/data-queries`
- HTTP port: environment variable **`DATA_API_COMPOSER_PORT`** (Spring `server.port=${DATA_API_COMPOSER_PORT}`). In the monorepo stack it is usually **6010**; when running locally, export the port you use.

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

Fields:

- `patientId`: patient identifier.
- `studyId`: study identifier.
- `startDate` and `endDate`: time range (ISO-8601).
- `dataTypes`: data types to query. Can include `all`.

Default configured types:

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

`data` contains the concatenation of responses from the processors called.

## Processor configuration

File: `src/main/resources/application.properties`

Base properties:

- `apidata.processors[n].datatype`
- `apidata.processors[n].baseurl`
- `apidata.processors[n].datapath`

Example:

```properties
apidata.processors[0].datatype=glucose
apidata.processors[0].baseurl=http://glucose-processor:6010
apidata.processors[0].datapath=/api/data
```

## Local execution

```bash
export DATA_API_COMPOSER_PORT=6010
./mvnw spring-boot:run
```

## Tests

```bash
./mvnw test
```

## Use with the monorepo Docker Compose

The Compose project uses a project profile and service profile defined in your `.env`. The usual approach is to use the script that creates the network and volumes:

```bash
cd infrastructure
./deployment.sh
```

Or, if you already have the `carp-${PROFILE}` network and the variables are loaded:

```bash
docker compose --profile "${PROFILE}" -p "gluconext-${PROFILE}" up -d data-api-composer
```

The service receives `DATA_API_COMPOSER_PORT` from Compose (see `infrastructure/docker-compose.yml`).
