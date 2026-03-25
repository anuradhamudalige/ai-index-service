# SG AI Index Service

## Overview

The AI Index Service is a Spring Boot application that creates Azure AI Search indexes for a given schema and processes files to index metadata and embeddings as a batch job. It focuses on extracting SQL metadata, generating embeddings using Azure OpenAI, and uploading documents to Azure Cognitive Search (vector + semantic search) in asynchronous batch processes.

This README is targeted at developers who want to run, test, or contribute to the service locally.

Key features:
- Create Azure AI Search indexes from a schema payload
- Parse SQL files and extract metadata for indexing
- Generate embeddings using Azure OpenAI and upload documents to Azure Cognitive Search
- Batch job tracking for long-running processing (asynchronous jobs)
- Flyway migrations and MSSQL datasource for persistent storage

## Quick facts
- Java: 21
- Spring Boot: 4.x
- Build: Maven (use the `mvn` CLI)
- Database: Microsoft SQL Server (MSSQL)
- Project layout: standard Maven layout with packages grouped into `presentation`, `application`, and `external`

Repository layout (important paths):
- Application sources: `src/main/java`
- Swagger / OpenAPI definition: `src/main/resources/swagger/swagger-input.yml`
- Flyway migrations: `src/main/resources/db/migration/`
- Application configuration: `src/main/resources/application.yml` (and profile-specific files)

---

## Prerequisites
- JDK 21+
- Maven 3.8+
- Microsoft SQL Server for the application datasource (local or remote)
- (Optional for full integration) Azure OpenAI and Azure Cognitive Search resources and credentials

Important: This project uses application configuration files (profile-specific `application-*.yml`) for all runtime configuration, including database connection strings and Azure endpoints/keys. Environment variables are not required by the application by default; edit the appropriate `application-*.yml` for your environment.

---

## Build
Use the Maven CLI from the project root (where `pom.xml` is located):

```bash
mvn clean install
```

If you need to run tests only:

```bash
mvn test
```

Generate a local code coverage report (JaCoCo):

```bash
mvn jacoco:report
```

---

## Run (local)

There are two common ways to run the service locally with the `local` profile:

1) Run via Maven plugin (recommended for development):

```bash
mvn -Dspring-boot.run.profiles=local spring-boot:run
```

2) Run the packaged jar (after `mvn clean install`):

```bash
java -jar target/ai-index-service-*.jar --spring.profiles.active=local
```

Configuration files to review/override for local development:
- `src/main/resources/application.yml` (base)
- `src/main/resources/application-local.yml` (local overrides, if present)

Database configuration (MSSQL) is controlled via `spring.datasource.*` entries in the active `application-*.yml`. Example properties to check:

```yaml
spring:
  datasource:
    url: jdbc:sqlserver://<host>:<port>;databaseName=<db>
    username: <user>
    password: <password>
```

To override the server port from the command line:

```bash
mvn -Dspring-boot.run.profiles=local spring-boot:run -Dserver.port=8081
```

---

## Key endpoints
The OpenAPI/Swagger spec is located at `src/main/resources/swagger/swagger-input.yml`. The service exposes several REST endpoints under `/v1`.

Notable endpoints (matching the current API):

- GET /v1/files/{id}
  - Get file metadata by numeric id

- POST /v1/index/create
  - Create an Azure AI Search index using a JSON payload (`CreateIndexRequest`)

- DELETE /v1/index/{name}
  - Delete an Azure AI Search index by name

- POST /v1/index/{indexName}/upload
  - Asynchronously upload SQL metadata documents to the named Azure AI Search index. Returns a queued `BatchJobResponse` with a `jobId` for progress tracking.

- POST /v1/sql/parse
  - Trigger SQL file parsing (asynchronous). Returns a `BatchJobResponse` (jobId)

- GET /v1/sql/parse/{jobId}/status
  - Get batch job status for a previously submitted job

- POST /v1/sql/retry
  - Retry failed SQL file processing

Actuator endpoints (if enabled in your profile):
- /actuator/health
- /actuator/info

Swagger UI (provided by the generated OpenAPI tooling in the project):
- /swagger-ui.html  (check this URL after app startup)

Example curl — trigger SQL parsing (returns 202 and a jobId):

```bash
curl -X POST http://localhost:8080/v1/sql/parse -H "Content-Type: application/json"
```

Example curl — start index upload to `my-index`:

```bash
curl -X POST "http://localhost:8080/v1/index/my-index/upload" -H "Content-Type: application/json"
```

Example curl — get job status:

```bash
curl http://localhost:8080/v1/sql/parse/{jobId}/status
```

Replace `{jobId}` with the job id returned in the `BatchJobResponse`.

---

## Flyway migrations & MSSQL

This project uses Flyway for schema migrations. Migration scripts live in `src/main/resources/db/migration/` and are applied at startup when Flyway is enabled in the active profile.

The application uses Microsoft SQL Server as the datasource for persistence. Ensure your `spring.datasource` settings in the active `application-*.yml` point to a reachable SQL Server instance before starting the application.

---

## Configuration & Profiles

Configuration is externalized in `application.yml` and profile-specific files. Typical profiles you might use are:
- `local` — for local development (override DB, timeouts, feature flags)
- `dev`, `sit`, `uat`, `prod` — environment-specific configs are usually managed in your deployment/config repo

How to activate the `local` profile when running with Maven:

```bash
mvn -Dspring-boot.run.profiles=local spring-boot:run
```

Alternatively, set `SPRING_PROFILES_ACTIVE=local` in the environment or pass `--spring.profiles.active=local` to the jar.

Important config files to review:
- `src/main/resources/application.yml`
- `src/main/resources/swagger/swagger-input.yml`
- `src/main/resources/db/migration/` (Flyway)

---

## Testing

Run unit/integration tests with Maven:

```bash
mvn test
```

To run a single test class:

```bash
mvn -Dtest=MyTestClass test
```

---

## Troubleshooting

- Configuration errors: verify the active `application-*.yml` and `spring.datasource` entries for MSSQL connectivity.
- Connection errors to Azure services: confirm Azure endpoints and keys are correctly set in the active `application-*.yml`.
- Profile problems: confirm you are starting the app with the intended Spring profile (`-Dspring-boot.run.profiles=local` or `--spring.profiles.active=...`).
- Port conflicts: override `server.port` on the command line or change in the active profile.
- Flyway migrations not applied: ensure `spring.flyway.enabled=true` in the active profile and check application logs for Flyway output.

If you encounter errors building or running the project, include the full Maven output and the active profile when you ask for help.

---

## Contributing

1. Fork and create a feature branch
2. Implement the change with tests where applicable
3. Run `mvn clean install` and ensure tests pass
4. Open a pull request and describe the change

---

## License

This repository does not include a license file. Add a `LICENSE` if you want to make the project open source.

## Support / Contact

For questions related to this repository, open an issue or contact the maintainer listed in the OpenAPI contact section of `src/main/resources/swagger/swagger-input.yml`.

---

**Version:** 1.0.0.1-SNAPSHOT
**Updated:** 2026-02-20
