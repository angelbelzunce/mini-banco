# Mini-Banco

[![CI](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml/badge.svg)](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml)

[English version](README.md)

Un backend bancario pequeño hecho con cuatro microservicios en Spring Boot. Lo construí para practicar lo que necesita un proyecto bancario real: dinero exacto, transferencias atómicas, idempotencia, control de concurrencia, eventos fiables, seguridad con JWT, permisos por usuario, un API gateway, tests, Docker e integración continua.

> **Fuera de alcance:** es un proyecto de práctica, no un banco real. Los usuarios todavía no tienen roles.

## Demo

https://github.com/user-attachments/assets/b833f11d-7f5a-4178-b579-8b92268ccb7b

## Servicios

Solo el gateway es accesible desde fuera de Docker.

| Servicio | Puerto | Qué hace |
|---|---|---|
| `gateway-service` | 8090 | La única puerta de entrada. Envía cada petición al servicio que le toca. |
| `auth-service` | 8082 | Registra usuarios y les permite hacer login. El login devuelve un JWT. |
| `accounts-service` | 8080 | Cuentas y transferencias. Envía un evento a Kafka después de cada transferencia. |
| `notifications-service` | 8081 | Lee los eventos de transferencia y crea una notificación para quien envía y para quien recibe. |

```
cliente ──HTTP + JWT──> gateway-service
                           │
                           ├──/api/auth/**──────────> auth-service ──> PostgreSQL (auth_db)
                           │
                           ├──/api/accounts/**
                           │  /api/transfers/**─────> accounts-service ──> PostgreSQL (accounts_db + tabla outbox)
                           │                                │
                           │                                └──evento──> Kafka ──┐
                           │                                                     │
                           └──/api/notifications/**─> notifications-service <────┘
                                                            │
                                                            └──> PostgreSQL (notifications_db)
```

## Tecnologías

Java 21, Spring Boot 4, Maven, Spring Web, Spring Cloud Gateway, Spring Data JPA, Spring Security, JWT (JJWT, RS256), BCrypt, Jakarta Validation, springdoc-openapi (Swagger UI), PostgreSQL 17, Flyway, Apache Kafka, Jackson, JUnit 5, Mockito, Testcontainers, Docker, Docker Compose y GitHub Actions.

## Cómo arrancarlo

Solo necesitas Docker. Los servicios se compilan dentro de Docker con un build multi-stage, así que no hace falta Java ni Maven para arrancarlos.

1. Genera una pareja de claves RSA para los JWT. Si tienes Java, puedes hacerlo con `jshell`:

   ```java
   var generator = java.security.KeyPairGenerator.getInstance("RSA");
   generator.initialize(2048);
   var pair = generator.generateKeyPair();
   var encoder = java.util.Base64.getEncoder();
   System.out.println("JWT_PRIVATE_KEY=" + encoder.encodeToString(pair.getPrivate().getEncoded()));
   System.out.println("JWT_PUBLIC_KEY=" + encoder.encodeToString(pair.getPublic().getEncoded()));
   ```

2. Crea un archivo `.env` en la carpeta raíz con las credenciales de la base de datos y las dos claves:

   ```
   POSTGRES_USER=tu_usuario
   POSTGRES_PASSWORD=tu_contraseña
   JWT_PRIVATE_KEY=...
   JWT_PUBLIC_KEY=...
   ```

3. Arranca todo:

   ```bash
   docker compose up --build
   ```

Esto levanta los cuatro servicios, tres bases de datos PostgreSQL y Kafka.

## Endpoints

Todas las peticiones pasan por el gateway, en `localhost:8090`. La forma más fácil de probar la API es Swagger UI: http://localhost:8090/swagger-ui.html. El desplegable de arriba cambia entre las tres APIs.

1. Elige **auth**, llama a `register` y después a `login`, y copia el valor de `token`.
2. Elige **accounts** o **notifications**, pulsa **Authorize**, pega el token y confirma.
3. A partir de ahí, cada petición desde Swagger envía la cabecera `Authorization: Bearer <token>`, a través del gateway.

### Autenticación (`/api/auth`)

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| POST | `/api/auth/register` | Crear un usuario | 201, 409 |
| POST | `/api/auth/login` | Hacer login y obtener un JWT | 200, 401 |

### Cuentas y transferencias

Estos endpoints y el de notificaciones necesitan la cabecera `Authorization: Bearer <token>`. Sin un token válido, la respuesta es 401.

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| POST | `/api/accounts` | Crear una cuenta para el usuario que ha hecho login | 201, 400, 401 |
| GET | `/api/accounts/{id}` | Ver una de tus cuentas | 200, 401, 403, 404 |
| GET | `/api/accounts?page=0&size=10` | Listar tus cuentas (paginado) | 200, 401 |
| POST | `/api/transfers` | Hacer una transferencia desde una de tus cuentas. Necesita la cabecera `Idempotency-Key` | 201, 400, 401, 403, 404, 409, 422 |
| GET | `/api/transfers/{id}` | Ver una transferencia que has enviado o recibido | 200, 401, 403, 404 |

### Notificaciones

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| GET | `/api/notifications` | Listar tus notificaciones | 200, 401 |

### Ejemplo

```bash
# Registrar un usuario y hacer login
curl -X POST localhost:8090/api/auth/register -H "Content-Type: application/json" \
  -d '{"username": "ana", "password": "secret123"}'
curl -X POST localhost:8090/api/auth/login -H "Content-Type: application/json" \
  -d '{"username": "ana", "password": "secret123"}'
# → {"token": "eyJhbGciOiJSUzI1NiJ9..."}

TOKEN=eyJhbGciOiJSUzI1NiJ9...

# Crear dos cuentas
curl -X POST localhost:8090/api/accounts -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"holder": "Ana", "initialBalance": 1000.00}'
curl -X POST localhost:8090/api/accounts -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -d '{"holder": "Ana ahorro", "initialBalance": 50.00}'

# Transferir 100 de la cuenta 1 a la cuenta 2
curl -X POST localhost:8090/api/transfers -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" -H "Idempotency-Key: 7f9c2b1e-0001" \
  -d '{"sourceAccountId": 1, "targetAccountId": 2, "amount": 100.00, "transferType": "EXTERNAL"}'

# La cuenta 1 tiene ahora 899.00 (100 + 1 % de comisión externa)
curl localhost:8090/api/accounts/1 -H "Authorization: Bearer $TOKEN"

# Unos segundos después, Ana tiene una notificación de la transferencia
curl localhost:8090/api/notifications -H "Authorization: Bearer $TOKEN"
```

Si repites la misma transferencia con la misma `Idempotency-Key`, te devuelve la primera y el dinero no se vuelve a mover.

## Errores

Los errores usan el formato `ProblemDetail` (RFC 9457) y se gestionan en un solo sitio con `@RestControllerAdvice`.

| Código | Cuándo |
|---|---|
| 400 | La petición no es válida |
| 401 | Usuario o contraseña incorrectos, o un token que falta, no es válido o ha caducado |
| 403 | La cuenta es de otro usuario, o la transferencia no es tuya |
| 404 | La cuenta o la transferencia no existe |
| 409 | El nombre de usuario ya existe, u otra operación ha modificado la misma cuenta a la vez |
| 422 | Saldo insuficiente (importe + comisión) |

## Tests

Necesitas Java 21 y Docker arrancado, porque los tests de integración levantan un PostgreSQL real con Testcontainers. Cada servicio tiene sus propios tests:

```bash
cd accounts-service && ./mvnw verify
```

- **Unitarios** (JUnit 5 + Mockito): services, entidades, estrategias de comisión, y el publisher y el listener de Kafka.
- **Capa web y seguridad** (`@WebMvcTest`): los controllers con la configuración de seguridad real, y un 401 sin un token válido.
- **Integración** (`@SpringBootTest` + Testcontainers), con los dos casos más difíciles:
  - la misma `Idempotency-Key` enviada dos veces mueve el dinero una sola vez
  - dos hilos cargando la misma cuenta a la vez: solo uno lo consigue

GitHub Actions ejecuta `mvn verify` en los cuatro servicios en cada push y cada pull request.

## Decisiones de diseño

- **Dinero exacto y atómico.** El dinero va en `BigDecimal` (`NUMERIC(19,2)` en la base de datos), porque `double` no puede guardar valores como 0.1 de forma exacta. Cada transferencia va en un único método `@Transactional`: o cambian las dos cuentas, o ninguna.
- **Idempotencia.** El cliente envía una `Idempotency-Key`. Si ese usuario ya la usó, el servicio devuelve la primera transferencia y el dinero no se vuelve a mover. La pareja (usuario, clave) es `unique` en la base de datos, como segunda barrera.
- **Bloqueo optimista.** `Account` tiene un campo `@Version`. Si dos operaciones modifican la misma cuenta a la vez, una falla y la API devuelve 409.
- **Eventos fiables con el patrón Outbox.** La transferencia no llama a Kafka: guarda un `OutboxEvent` en la misma transacción, y una tarea programada envía los eventos pendientes a Kafka. Si Kafka está caído, los eventos esperan y no se pierde ninguno. El evento es un JSON con los nombres de usuario, así que `notifications-service` nunca llama a `accounts-service`, e ignora los eventos repetidos (consumidor idempotente). Sustituyó a una llamada REST con Resilience4j, para que una transferencia no dependa de que el otro servicio esté levantado.
- **JWT firmado con RSA (RS256).** Solo `auth-service` tiene la clave privada y firma los tokens; los demás servicios los comprueban con la clave pública, así que no pueden crearlos. Las contraseñas se guardan como hash con BCrypt. La API no guarda sesiones: cada petición trae su token.
- **Permisos por usuario.** El token dice quién es el usuario; cada servicio decide qué puede hacer. Las cuentas guardan su dueño, así que un usuario solo ve y usa sus propios datos, y una transferencia solo la pueden leer quien la envía y quien la recibe. Cualquier otro recibe un 403.
- **API gateway.** La única puerta de entrada: solo el gateway publica su puerto, y también sirve el Swagger de todos los servicios. Solo reparte las peticiones; cada servicio comprueba el token, porque solo él conoce sus propios permisos.
- **Patrón Strategy para las comisiones.** Una `CommissionStrategy` por tipo de transferencia: interna (gratis) y externa (1 %). Un tipo nuevo es una clase nueva, sin tocar `TransferService`.
- **Una base de datos por servicio, con Flyway.** Cada servicio tiene su propio PostgreSQL y sus propias migraciones SQL versionadas. Hibernate solo valida las tablas (`ddl-auto: validate`). Las credenciales y las claves vienen de variables de entorno.
