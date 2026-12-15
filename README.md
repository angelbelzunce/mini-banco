# Mini-Banco

[![CI](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml/badge.svg)](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml)

[Versión en español](README.es.md)

A small banking backend built with four Spring Boot microservices. I built it to practice the things a real banking project needs: exact money handling, atomic transfers, idempotency, concurrency control, reliable events, JWT security, per-user authorization, an API gateway, testing, Docker and CI.

> **Out of scope:** this is a practice project, not a real bank. Users have no roles yet.

## Demo

https://github.com/user-attachments/assets/a02b2b1f-d9ea-4428-9e1a-4cb9e00234a9

## Services

Only the gateway is reachable from outside Docker. The other services listen on their port inside the Docker network, and only the gateway can call them.

| Service | Port | What it does |
|---|---|---|
| `gateway-service` | 8090 | The single entry point. It routes each request to the right service by its path. It has no business logic and no database. |
| `auth-service` | 8082 | Registers users (passwords hashed with BCrypt) and logs them in. The login returns a JWT signed with an RSA private key. |
| `accounts-service` | 8080 | Accounts and transfers. Every request needs a valid JWT, and each user can only see and use their own accounts. Stores data in PostgreSQL and sends an event to Kafka after each transfer, using the Outbox pattern. |
| `notifications-service` | 8081 | Listens to the transfer events from Kafka and creates a notification for the sender and another for the recipient. Every request needs a valid JWT, and each user only sees their own notifications. |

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

All the requests go through the gateway, at `localhost:8090`.

The easiest way to see and try the API is Swagger UI, in the gateway: http://localhost:8090/swagger-ui.html. It is generated from the code of each service, and the selector at the top switches between the three APIs.

1. Select **auth**, call `register` and then `login`, and copy the `token` value.
2. Select **accounts** or **notifications**, click **Authorize**, paste the token and confirm.
3. Every request from Swagger now sends the `Authorization: Bearer <token>` header, through the gateway.

### Authentication (`/api/auth`)

| Method | Path | Description | Responses |
|---|---|---|---|
| POST | `/api/auth/register` | Create a user | 201, 409 |
| POST | `/api/auth/login` | Log in and get a JWT | 200, 401 |

### Accounts and transfers

All endpoints need the header `Authorization: Bearer <token>`. Without a valid token, the answer is 401. The owner of an account is always the user of the token, never a field of the request.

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

Notifications can't be created by hand. They are only created from the transfer events.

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

Response of the transfer (`201 Created`):

```json
{
  "id": 1,
  "sourceAccountId": 1,
  "targetAccountId": 2,
  "amount": 100.00,
  "status": "COMPLETED",
  "createdAt": "2026-11-17T10:30:00.123456"
}
```

If you send the same request again with the same `Idempotency-Key`, you get this same transfer back and the money doesn't move again.

## Errors

Errors use the `ProblemDetail` format (RFC 9457), handled in one place with `@RestControllerAdvice`.

| Status | When |
|---|---|
| 400 | The request body is not valid |
| 401 | Wrong username or password, or a missing, invalid or expired token |
| 403 | The account belongs to another user, or the transfer is not yours |
| 404 | The account or the transfer does not exist |
| 409 | The username already exists, or another operation changed the same account at the same time |
| 422 | Not enough balance (amount + commission) |

## Tests

To run the tests you need Java 21. Docker must be running, because the integration tests start a real PostgreSQL with Testcontainers. The commands are for Bash (on Windows, use Git Bash). Each service has its own tests:

```bash
cd accounts-service && ./mvnw verify
```

- **Unit tests** (JUnit 5 + Mockito): services, entities, commission strategies, and the Kafka publisher and listener. The publisher test checks the exact JSON sent to Kafka, and the listener test checks that the same JSON creates both notifications.
- **Web layer tests** (`@WebMvcTest`): the controllers, with the real security configuration.
- **Security tests** (`SecurityConfigTest`): in accounts-service and notifications-service, a request without a token or with an invalid one gets 401.
- **Integration tests** (`@SpringBootTest` + Testcontainers). They include:
  - the same `Idempotency-Key` sent twice moves the money only once, and two users can use the same key
  - two threads debiting the same account at the same time: only one succeeds, and only one outbox event is saved
  - a user can't transfer from another user's account, and no money moves
  - each user only lists their own accounts and their own notifications
  - the same event received twice creates only one notification per user

The tests use their own RSA keys in `application-test.yaml`. The real private key only lives in `.env`, which is not in the repository.

GitHub Actions runs `mvn verify` for the four services on every push and pull request.

## Design decisions

- **`BigDecimal` for money.** `double` can't store values like 0.1 exactly. Balances are `NUMERIC(19,2)` in the database.
- **Atomic transfers.** The whole transfer runs in one `@Transactional` method: both accounts change, or none of them.
- **Idempotency.** The client sends an `Idempotency-Key`. If that user already used the key, the service returns the first transfer and does not move the money again. The key is unique per user, so two users can't see or block each other's transfers. The pair (user, key) is also `unique` in the database, as a second line of defense.
- **Optimistic locking.** `Account` has a `@Version` field. If two operations update the same account at the same time, one of them fails and the API returns 409.
- **Authentication and authorization.** The JWT says who the user is; the service decides what they can do. Each account stores its owner, taken from the token. A user can only move money from their own accounts and only see their own data. A transfer can be seen by the sender and the recipient. Anyone else gets 403.
- **Strategy pattern for commissions.** `CommissionStrategy` has one implementation per transfer type: internal (no commission) and external (1%). Adding a new type means adding a new class, without changing `TransferService`.
- **API gateway.** Clients only know one address, and in Docker Compose only the gateway publishes its port, so nobody can skip it. It also serves the Swagger UI of the three services: their API docs say that requests go to `/`, so Swagger sends them to the gateway. The gateway routes by path and doesn't check tokens: each service checks the JWT and its own permissions, because only `accounts-service` knows who owns each account. The service addresses come from environment variables, so the same gateway runs from the IDE and in Docker.
- **Kafka instead of a REST call.** First, `accounts-service` called `notifications-service` by REST, protected with Resilience4j (timeout, retry and circuit breaker). Then I replaced it with a Kafka event, so the transfer doesn't depend on the other service being up.
- **Outbox pattern.** A database transaction can't include a message sent to Kafka. So the transfer doesn't talk to Kafka: it saves an `OutboxEvent` in the same transaction. Both are saved, or none. A scheduled job (`@Scheduled`) reads the pending events every 5 seconds, sends them to Kafka in order, and marks each one as sent only after Kafka confirms it. If Kafka is down, the events wait in the table and are sent when it comes back. No event is lost.
- **Events that carry their data.** The Kafka message is JSON with the transfer id and the usernames of the sender and the recipient. `notifications-service` has everything it needs, so it never calls `accounts-service`. Each service has its own copy of the event class: what has to match is the JSON, not the Java code.
- **Idempotent consumer.** The Outbox gives at-least-once delivery: if the app crashes right after Kafka confirms an event, that event is sent again. `notifications-service` ignores repeated events (`saveIfAbsent`), and the pair (transfer, user) is also `unique` in its table.
- **A separate authentication service.** `auth-service` is the only service that knows the users and their passwords. Passwords are stored as BCrypt hashes, never in plain text. A failed login gives the same message whether the user exists or not, so nobody can find out which usernames exist.
- **JWT signed with RSA (RS256).** `auth-service` signs the tokens with a private key that only it has. `accounts-service` and `notifications-service` check them with the public key in a `JwtAuthenticationFilter`, which runs before every request. With a shared secret, any service that can check tokens could also create them; with a public key, it can only check them. The API is stateless: no sessions, every request brings its token. In production, the identity part would usually be a dedicated tool such as Keycloak.
- **Database migrations with Flyway.** The tables are created and changed by versioned SQL scripts in `db/migration`, not by Hibernate. Hibernate only validates that the tables match the entities (`ddl-auto: validate`). The integration tests run the same scripts on a real PostgreSQL.
- **Database per service.** Each microservice has its own PostgreSQL database and its own Flyway migrations. No service reads the other's tables.
- **Spring profiles.** The `dev` profile has the local database settings. Credentials and keys come from environment variables, never from the code.
