# Purchase Request Management

## Product

Purchase Request Management is a Java 21 and Spring Boot application for managing purchase requests.

The application is a modular monolith: one Spring Boot application, one PostgreSQL database, and an outbound REST integration with an external budget service.

## Core item

The core item is a purchase request.

Each purchase request has:
- A UUID identifier.
- A unique business key.
- A title.
- A status.

The application validates status transitions and prevents a purchase request from being ordered before it is approved.

## Business purpose

The application manages the lifecycle of purchase requests. It validates business rules, persists requests in PostgreSQL, controls access using JWT authentication, and checks the available budget before approval.

## Status table

| From | To | Allowed |
|---|---|---|
| DRAFT | APPROVED | Yes |
| APPROVED | ORDERED | Yes |
| DRAFT | ORDERED | No — ordering before approval is forbidden |
| RECEIVED | DRAFT | No — received requests cannot return to draft |

The domain policy also supports the transition `ORDERED -> RECEIVED`.

## Forbidden — why

- `DRAFT -> ORDERED`: a request must be approved before it can be ordered.
- `RECEIVED -> DRAFT`: a received request has completed its purchasing process and cannot return to draft.

These restrictions protect the purchasing workflow and prevent invalid business operations.

## Architecture

The application is implemented as one modular monolith.

Main package structure:

```text
com.example.purchase
├── config
├── domain
├── dto
├── client
├── handler
├── persistence
└── security
```

Responsibilities:

- `config` — Spring Boot application configuration and dependency wiring.
- `domain` — business rules, identifiers, statuses, and policies.
- `dto` — request and response data transfer objects.
- `client` — outbound integration with the external budget service.
- `handler` — REST controllers and HTTP request handling.
- `persistence` — JPA entities, repositories, and database access.
- `security` — JWT authentication and authorization.

Dependencies point inward toward the domain. The domain contains plain Java business logic and does not depend on Spring, JPA, HTTP, or database technologies.

The application remains one deployable program with one database. The external budget service is an integration, not a second application module or a separate backend created for this project.

## REST API

Base URL:

`/api/v1/purchase-requests`

### Create a purchase request

`POST /api/v1/purchase-requests`

Example request:

```json
{
  "businessKey": "PR-TEST-001",
  "title": "Test purchase request"
}
```

Possible responses:

- `201 Created` — purchase request created. The response includes a `Location` header.
- `400 Bad Request` — validation error.
- `409 Conflict` — duplicate business key.

### Get a purchase request

`GET /api/v1/purchase-requests/{id}`

The `id` parameter is a UUID.

Possible responses:

- `200 OK` — purchase request found.
- `400 Bad Request` — invalid UUID.
- `404 Not Found` — purchase request does not exist.

### Approve a purchase request

`POST /api/v1/purchase-requests/{id}/approve`

This operation is available only to users with the `APPROVER` role. Before approval, the application performs the required budget check.

Possible responses include:

- `200 OK` — approval completed.
- `403 Forbidden` — user does not have permission.
- `503 Service Unavailable` — budget service is unavailable.
- `422 Unprocessable Entity` — budget service rejected the request.

The API supports creating, reading, and the protected approval operation. It does not expose general update, delete, or list endpoints.

## Error responses

Errors use the following JSON structure:

```json
{
  "code": "FORBIDDEN",
  "message": "not allowed for your role",
  "correlationId": "uuid"
}
```

Supported error codes include:

- `VALIDATION`
- `NOT_FOUND`
- `DUPLICATE`
- `UNAUTHENTICATED`
- `FORBIDDEN`
- `DOWNSTREAM`
- `DOWNSTREAM_REJECTED`
- `INTERNAL`

The application supports the `X-Correlation-Id` request header.

## API documentation

Swagger UI:

`http://localhost:8080/swagger-ui/index.html`

OpenAPI specification:

`http://localhost:8080/v3/api-docs`

## Database

The application uses PostgreSQL, JPA, and Flyway database migrations.

Development database settings:

- Database: `css`
- Host: `localhost`
- Port: `5432`
- Username: `css`

Flyway manages database schema changes. Hibernate uses schema validation rather than automatically creating or updating tables.

## Configuration

The application uses Spring profiles.

- `application.yaml` — shared configuration.
- `application-dev.yaml` — local development configuration.
- `application-prod.yaml` — production configuration using environment variables.

Datasource and downstream settings are configured externally and bound through configuration properties.

Development downstream settings:

- Base URL: `http://localhost:9090`
- Timeout: `2s`

The application listens on the port provided by the `PORT` environment variable, defaulting to `8080`.

Production credentials and secrets must be provided through environment variables and must not be committed to Git.

## Health check

Actuator health endpoint:

`http://localhost:8080/actuator/health`

Expected response:

```json
{
  "status": "UP"
}
```

Only the `health` and `info` actuator endpoints are exposed. Sensitive actuator endpoints are not publicly available.

## Lab 5 — Spring Security and JWT

### Authentication

The application uses JWT-based authentication with Spring Security.

Login endpoint:

`POST /api/v1/auth/login`

Example request:

```json
{
  "username": "requester",
  "password": "requester-dev"
}
```

A successful response contains:

- `accessToken` — JWT token.
- `tokenType` — Bearer.
- `expiresIn` — 900 seconds.

JWT uses HS256, has a 15-minute lifetime, and includes the issuer, username, and roles.

### Development users

| Username | Password | Role |
|---|---|---|
| requester | requester-dev | ROLE_REQUESTER |
| approver | approver-dev | ROLE_APPROVER |

These accounts are for development only.

### Role permissions

| Action | REQUESTER | APPROVER |
|---|---|---|
| Create purchase request | Allowed | Allowed |
| View purchase request | Allowed | Allowed |
| Approve purchase request | Forbidden (403) | Allowed (200) |

### Protected endpoints

| Endpoint | Access |
|---|---|
| `POST /api/v1/auth/login` | Public |
| `GET /actuator/health` | Public |
| `GET /api/me` | Authenticated users |
| `POST /api/v1/purchase-requests` | REQUESTER, APPROVER |
| `GET /api/v1/purchase-requests/{id}` | REQUESTER, APPROVER |
| `POST /api/v1/purchase-requests/{id}/approve` | APPROVER only |

### Security error responses

- Missing or invalid JWT: `401 UNAUTHENTICATED`.
- Invalid username or password: `401 UNAUTHENTICATED`.
- Insufficient role permissions: `403 FORBIDDEN`.

The application uses stateless authentication. Passwords are encoded using BCrypt. Development users are configured for the `dev` profile.

### Verification

The security implementation is tested for:

- Successful login for REQUESTER and APPROVER.
- JWT authentication for protected endpoints.
- REQUESTER receives `403` when attempting to approve a request.
- APPROVER can approve a request.
- Updated status is persisted in PostgreSQL.
- `/api/me` returns the authenticated username and authorities.

## Lab 6 — Integrations, Docker and CI

### Downstream integration

The application uses Spring `RestClient` to communicate with an external budget service.

The downstream request is:

`POST /budget/check`

The request sends the purchase request business key to check the budget before approval.

This is a required call. A purchase request is approved only after the budget check succeeds.

### Downstream error handling

| Downstream result | Application response | Purchase request status |
|---|---|---|
| 2xx | Approval continues | Updated after successful approval |
| Timeout or connection refused | 503 DOWNSTREAM | Unchanged |
| 429 or 5xx | 503 DOWNSTREAM | Unchanged |
| Other 4xx | 422 DOWNSTREAM_REJECTED | Unchanged |

A repeated approval request does not call the downstream service again if the request is already approved.

The downstream POST is attempted only once. No automatic retries are performed.

### Correlation ID

The application uses `CorrelationFilter` to create or preserve the `X-Correlation-Id` header.

The same correlation ID is used in:

- HTTP response headers.
- Error response bodies.
- Outbound downstream requests.
- Application logs.

The ID is stored in MDC and is also available to security error handlers.

### Timeout configuration

The downstream connection and read timeouts are configured using `DownstreamProperties`.

The development profile keeps the timeout at `2s`. The shorter `200ms` timeout is used only in the socket timeout test.

### Docker

The application is packaged using a Dockerfile.

The runtime image uses Java 21 JRE and runs as a non-root user.

The application listens on port `8080`.

The `.dockerignore` file excludes build output and local environment files.

### Continuous Integration

GitHub Actions runs the Maven verification workflow on pushes and pull requests.

The workflow uses:

- Ubuntu.
- Java 21 (Temurin).
- PostgreSQL 16.
- Maven dependency caching.

The verification command is:

```bash
mvn -B -ntp verify
```

The CI workflow runs tests and verifies the application build.

### Continuous Deployment

The deployment stage must run only after successful CI verification and only for pushes to the `main` branch.

The deployment hook must be stored as a GitHub Actions secret and must not be committed to the repository.

Deployment configuration and public hosting are documented separately when the deployment environment is configured.

## Verification

Run all tests and verify the project.

On Windows PowerShell:

```powershell
.\mvnw.cmd "-Dmaven.repo.local=C:\maven-repository" -B -ntp verify
```

Start the application:

```powershell
.\mvnw.cmd spring-boot:run
```

The project has previously completed Maven verification successfully, including tests for downstream timeout handling and the single-request behavior for a downstream `503` response.

## Git and repository rules

- Keep application source code and configuration in this repository.
- Do not commit passwords, JWT secrets, `.env` files, or deployment hooks.
- Do not commit the Maven `target/` directory.
- Use branches and pull requests for project changes.
- Run Maven verification before merging changes.