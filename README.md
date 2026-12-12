# Purchase Request Management

A Java 21 and Spring Boot application for managing purchase request status transitions.

## Business purpose

The application validates status transitions for purchase requests and prevents ordering before a request is approved.

## Status transition table

| From | To | Allowed |
|---|---|---|
| DRAFT | APPROVED | Yes |
| APPROVED | ORDERED | Yes |
| DRAFT | ORDERED | No |
| RECEIVED | DRAFT | No |

The policy also allows the transition ORDERED -> RECEIVED.

## Package architecture

```text
com.example.purchase
├── config
│   ├── Application
│   └── PurchaseRequestService
├── domain
│   ├── PurchaseRequestId
│   ├── PurchaseRequestStatus
│   ├── PurchaseRequestPolicy
│   ├── Rule
│   ├── RuleChain
│   ├── TransitionRule
│   └── UnapprovedCannotOrderRule
├── dto
├── client
└── handler
```

Dependencies point inward toward the domain.

- `config` starts Spring Boot and wires the rules.
- `PurchaseRequestService` uses the injected `Rule`.
- `domain` contains plain Java business logic and does not import Spring.
- `dto` is reserved for data transfer objects.
- `client` is reserved for outbound integrations.
- `handler` is reserved for request handling.

## Verification

Run the tests and verify the project:

```bash
./mvnw -q verify
```

On Windows PowerShell:

```powershell
.\mvnw.cmd -q verify
```

Start the application:

```powershell
.\mvnw.cmd spring-boot:run
```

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

Successful response contains:
- `accessToken` — JWT token
- `tokenType` — Bearer
- `expiresIn` — 900 seconds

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

### Error responses

| Situation | HTTP status | Error code |
|---|---|---|
| Missing or invalid JWT | 401 | UNAUTHENTICATED |
| Invalid username or password | 401 | UNAUTHENTICATED |
| Insufficient role permissions | 403 | FORBIDDEN |

Error response format:

```json
{
  "code": "FORBIDDEN",
  "message": "not allowed for your role",
  "correlationId": "uuid"
}
```

### Verification

The following checks were performed:

- Successful login for REQUESTER and APPROVER.
- JWT authentication for protected endpoints.
- REQUESTER receives 403 when attempting to approve a request.
- APPROVER successfully approves a request.
- Updated APPROVED status is persisted in PostgreSQL.
- `/api/me` returns the authenticated username and authorities.
- `mvn -q verify` completes successfully.

## Lab 6 — Integrations, Docker and CI

### Downstream integration

The application uses Spring `RestClient` to communicate with an external budget service.

The downstream request is:

`POST /budget/check`

The request sends the purchase request business key to check the budget before approval.

This is a required call. The purchase request is approved only after the budget check succeeds.

### Downstream error handling

| Downstream result | Application response | Purchase request status |
|---|---|---|
| 2xx | Approval continues | APPROVED |
| Timeout or connection refused | 503 DOWNSTREAM | Unchanged |
| 429 or 5xx | 503 DOWNSTREAM | Unchanged |
| Other 4xx | 422 DOWNSTREAM_REJECTED | Unchanged |

A repeated approval request does not call the downstream service again if the request is already APPROVED.

The downstream POST is attempted only once. No automatic retries are performed.

### Correlation ID

The application uses `CorrelationFilter` to create or preserve the `X-Correlation-Id` header.

The same correlation ID is used in:
- HTTP response headers
- Error response bodies
- Outbound downstream requests
- Application logs

The ID is stored in MDC and is also available to security error handlers.

### Timeout configuration

The downstream connection and read timeouts are configured using `DownstreamProperties`.

The development profile keeps the timeout at `2s`. The shorter `200ms` timeout is used only in the socket timeout test.

### Docker

The application is packaged using a multi-stage Docker build.

The runtime image uses Java 21 JRE and runs as a non-root user.

The application listens on port `8080`.

### CI

GitHub Actions runs the Maven verification workflow on pushes and pull requests.

The workflow uses Java 21 and PostgreSQL 16 and runs:

```bash
mvn -B -ntp verify
```

There is no deployment job.

### Verification

The project is verified with:

```powershell
.\mvnw.cmd "-Dmaven.repo.local=C:\maven-repository" -B -ntp verify
```

The tests cover downstream timeout handling and the single-request behavior for a downstream 503 response.

