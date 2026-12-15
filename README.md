# Mini-Banco

[![CI](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml/badge.svg)](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml)

[Versión en español](README.es.md)

A small banking backend built with four Spring Boot microservices. I built it to practice the things a real banking project needs: exact money handling, atomic transfers, idempotency, concurrency control, reliable events, JWT security, per-user authorization, an API gateway, testing, Docker and CI.

> **Out of scope:** this is a practice project, not a real bank. Users have no roles yet.

## Demo

https://github.com/user-attachments/assets/a02b2b1f-d9ea-4428-9e1a-4cb9e00234a9

## Services

Only the gateway is reachable from outside Docker.

| Service | Port | What it does |
|---|---|---|
| `gateway-service` | 8090 | The single entry point. Routes each request to the right service. |
| `auth-service` | 8082 | Registers users and logs them in. The login returns a JWT. |
| `accounts-service` | 8080 | Accounts and transfers. Sends an event to Kafka after each transfer. |
| `notifications-service` | 8081 | Reads the transfer events and creates a notification for the sender and the recipient. |

```
client ──HTTP + JWT──> gateway-service
                          │
                          ├──/api/auth/**──────────> auth-service ──> PostgreSQL (auth_db)
                          │
                          ├──/api/accounts/**
                          │  /api/transfers/**─────> accounts-service ──> PostgreSQL (accounts_db + outbox table)
                          │                                │
                          │                                └──event──> Kafka ──┐
                          │                                                    │
                          └──/api/notifications/**─> notifications-service <───┘
                                                           │
                                                           └──> PostgreSQL (notifications_db)
```

## Tech stack

Java 21, Spring Boot 4, Maven, Spring Web, Spring Cloud Gateway, Spring Data JPA, Spring Security, JWT (JJWT, RS256), BCrypt, Jakarta Validation, springdoc-openapi (Swagger UI), PostgreSQL 17, Flyway, Apache Kafka, Jackson, JUnit 5, Mockito, Testcontainers, Docker, Docker Compose and GitHub Actions.

## How to run it

You only need Docker. The services are compiled inside Docker with a multi-stage build, so you don't need Java or Maven to run them.

1. Generate an RSA key pair for the JWTs. With Java installed, you can do it with `jshell`:

   ```java
   var generator = java.security.KeyPairGenerator.getInstance("RSA");
   generator.initialize(2048);
   var pair = generator.generateKeyPair();
   var encoder = java.util.Base64.getEncoder();
   System.out.println("JWT_PRIVATE_KEY=" + encoder.encodeToString(pair.getPrivate().getEncoded()));
   System.out.println("JWT_PUBLIC_KEY=" + encoder.encodeToString(pair.getPublic().getEncoded()));
   ```

2. Create a `.env` file in the root folder with the database credentials and the two keys:

   ```
   POSTGRES_USER=your_user
   POSTGRES_PASSWORD=your_password
   JWT_PRIVATE_KEY=...
   JWT_PUBLIC_KEY=...
   ```

3. Start everything:

   ```bash
   docker compose up --build
   ```

This starts the four services, three PostgreSQL databases and Kafka.

## Endpoints

All the requests go through the gateway, at `localhost:8090`. The easiest way to try the API is Swagger UI: http://localhost:8090/swagger-ui.html. The selector at the top switches between the three APIs.

1. Select **auth**, call `register` and then `login`, and copy the `token` value.
2. Select **accounts** or **notifications**, click **Authorize**, paste the token and confirm.
3. Every request from Swagger now sends the `Authorization: Bearer <token>` header, through the gateway.

### Authentication (`/api/auth`)

| Method | Path | Description | Responses |
|---|---|---|---|
| POST | `/api/auth/register` | Create a user | 201, 409 |
| POST | `/api/auth/login` | Log in and get a JWT | 200, 401 |

### Accounts and transfers

These endpoints and the notifications one need the header `Authorization: Bearer <token>`. Without a valid token, the answer is 401.

| Method | Path | Description | Responses |
|---|---|---|---|
| POST | `/api/accounts` | Create an account for the logged-in user | 201, 400, 401 |
| GET | `/api/accounts/{id}` | Get one of your accounts | 200, 401, 403, 404 |
| GET | `/api/accounts?page=0&size=10` | List your accounts (paginated) | 200, 401 |
| POST | `/api/transfers` | Make a transfer from one of your accounts. Needs the `Idempotency-Key` header | 201, 400, 401, 403, 404, 409, 422 |
| GET | `/api/transfers/{id}` | Get a transfer you sent or received | 200, 401, 403, 404 |

### Notifications

| Method | Path | Description | Responses |
|---|---|---|---|
| GET | `/api/notifications` | List your notifications | 200, 401 |

### Example

```bash
# Register a user and log in
curl -X POST localhost:8090/api/auth/register -H "Content-Type: application/json" \
  -d '{"username": "ana", "password": "secret123"}'
curl -X POST localhost:8090/api/auth/login -H "Content-Type: application/json" \
  -d '{"username": "ana", "password": "secret123"}'
# → {"token": "eyJhbGciOiJSUzI1NiJ9..."}

TOKEN=eyJhbGciOiJSUzI1NiJ9...

# Create two accounts
curl -X POST localhost:8090/api/accounts -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"holder": "Ana", "initialBalance": 1000.00}'
curl -X POST localhost:8090/api/accounts -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"holder": "Ana savings", "initialBalance": 50.00}'

# Transfer 100 from account 1 to account 2
curl -X POST localhost:8090/api/transfers -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -H "Idempotency-Key: 7f9c2b1e-0001" \
  -d '{"sourceAccountId": 1, "targetAccountId": 2, "amount": 100.00, "transferType": "EXTERNAL"}'

# Account 1 now has 899.00 (100 + 1% external commission)
curl localhost:8090/api/accounts/1 -H "Authorization: Bearer $TOKEN"

# A few seconds later, Ana has a notification for the transfer
curl localhost:8090/api/notifications -H "Authorization: Bearer $TOKEN"
```

If you send the same transfer again with the same `Idempotency-Key`, you get the first transfer back and the money doesn't move again.

## Errors

Errors use the `ProblemDetail` format (RFC 9457), handled in one place with `@RestControllerAdvice`.

| Status | When |
|---|---|
| 400 | The request is not valid |
| 401 | Wrong username or password, or a missing, invalid or expired token |
| 403 | The account belongs to another user, or the transfer is not yours |
| 404 | The account or the transfer does not exist |
| 409 | The username already exists, or another operation changed the same account at the same time |
| 422 | Not enough balance (amount + commission) |

## Tests

You need Java 21 and Docker running, because the integration tests start a real PostgreSQL with Testcontainers. Each service has its own tests:

```bash
cd accounts-service && ./mvnw verify
```

- **Unit tests** (JUnit 5 + Mockito): services, entities, commission strategies, and the Kafka publisher and listener.
- **Web layer and security tests** (`@WebMvcTest`): the controllers with the real security configuration, and 401 without a valid token.
- **Integration tests** (`@SpringBootTest` + Testcontainers), including the two hardest cases:
  - the same `Idempotency-Key` sent twice moves the money only once
  - two threads debiting the same account at the same time: only one succeeds

GitHub Actions runs `mvn verify` for the four services on every push and pull request.

## Design decisions

- **Exact and atomic money.** Money is `BigDecimal` (`NUMERIC(19,2)` in the database), because `double` can't store values like 0.1 exactly. Each transfer runs in one `@Transactional` method: both accounts change, or none.
- **Idempotency.** The client sends an `Idempotency-Key`. If that user already used it, the service returns the first transfer and the money doesn't move again. The pair (user, key) is `unique` in the database, as a second line of defense.
- **Optimistic locking.** `Account` has a `@Version` field. If two operations change the same account at the same time, one fails and the API returns 409.
- **Reliable events with the Outbox pattern.** The transfer doesn't call Kafka: it saves an `OutboxEvent` in the same transaction, and a scheduled job sends the pending events to Kafka. If Kafka is down, the events wait and nothing is lost. The event is JSON with the usernames, so `notifications-service` never calls `accounts-service`, and it ignores repeated events (idempotent consumer). This replaced a REST call with Resilience4j, so a transfer doesn't depend on the other service being up.
- **JWT signed with RSA (RS256).** Only `auth-service` has the private key and signs tokens; the other services check them with the public key, so they can't create tokens. Passwords are BCrypt hashes. The API is stateless: every request brings its token.
- **Per-user authorization.** The token says who the user is; each service decides what they can do. Accounts store their owner, so a user only sees and uses their own data, and a transfer can only be read by its sender and recipient. Anyone else gets 403.
- **API gateway.** The single entry point: only the gateway publishes its port, and it also serves the Swagger UI of all services. It only routes; each service checks the token, because only it knows its own permissions.
- **Strategy pattern for commissions.** One `CommissionStrategy` per transfer type: internal (free) and external (1%). A new type is a new class, without changing `TransferService`.
- **Database per service, with Flyway.** Each service has its own PostgreSQL and its own versioned SQL migrations. Hibernate only validates the tables (`ddl-auto: validate`). Credentials and keys come from environment variables.
