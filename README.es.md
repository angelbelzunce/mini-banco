# Mini-Banco

[![CI](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml/badge.svg)](https://github.com/angelbelzunce/mini-banco/actions/workflows/ci.yaml)

[English version](README.md)

Un backend bancario pequeño hecho con cuatro microservicios en Spring Boot. Lo construí para practicar lo que necesita un proyecto bancario real: dinero exacto, transferencias atómicas, idempotencia, control de concurrencia, eventos fiables, seguridad con JWT, permisos por usuario, un API gateway, tests, Docker e integración continua.

> **Fuera de alcance:** es un proyecto de práctica, no un banco real. Los usuarios todavía no tienen roles.

## Demo

https://github.com/user-attachments/assets/b833f11d-7f5a-4178-b579-8b92268ccb7b

## Servicios

Solo el gateway es accesible desde fuera de Docker. Los demás servicios escuchan en su puerto dentro de la red de Docker, y solo el gateway puede llamarlos.

| Servicio | Puerto | Qué hace |
|---|---|---|
| `gateway-service` | 8090 | La única puerta de entrada. Envía cada petición al servicio que le toca según su ruta. No tiene lógica de negocio ni base de datos. |
| `auth-service` | 8082 | Registra usuarios (con la contraseña en BCrypt) y les permite hacer login. El login devuelve un JWT firmado con una clave privada RSA. |
| `accounts-service` | 8080 | Cuentas y transferencias. Todas las peticiones necesitan un JWT válido, y cada usuario solo puede ver y usar sus propias cuentas. Guarda los datos en PostgreSQL y envía un evento a Kafka después de cada transferencia, con el patrón Outbox. |
| `notifications-service` | 8081 | Escucha los eventos de transferencia de Kafka y crea una notificación para quien envía y otra para quien recibe. Todas las peticiones necesitan un JWT válido, y cada usuario solo ve sus propias notificaciones. |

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

Todas las peticiones pasan por el gateway, en `localhost:8090`.

La forma más fácil de ver y probar la API es Swagger UI, en el gateway: http://localhost:8090/swagger-ui.html. Se genera a partir del código de cada servicio, y el desplegable de arriba cambia entre las tres APIs.

1. Elige **auth**, llama a `register` y después a `login`, y copia el valor de `token`.
2. Elige **accounts** o **notifications**, pulsa **Authorize**, pega el token y confirma.
3. A partir de ahí, cada petición desde Swagger envía la cabecera `Authorization: Bearer <token>`, a través del gateway.

### Autenticación (`/api/auth`)

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| POST | `/api/auth/register` | Crear un usuario | 201, 409 |
| POST | `/api/auth/login` | Hacer login y obtener un JWT | 200, 401 |

### Cuentas y transferencias

Todos los endpoints necesitan la cabecera `Authorization: Bearer <token>`. Sin un token válido, la respuesta es 401. El dueño de una cuenta es siempre el usuario del token, nunca un campo de la petición.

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

Las notificaciones no se pueden crear a mano. Solo se crean a partir de los eventos de transferencia.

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

Respuesta de la transferencia (`201 Created`):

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

Si repites la misma petición con la misma `Idempotency-Key`, te devuelve esta misma transferencia y el dinero no se vuelve a mover.

## Errores

Los errores usan el formato `ProblemDetail` (RFC 9457) y se gestionan en un solo sitio con `@RestControllerAdvice`.

| Código | Cuándo |
|---|---|
| 400 | El cuerpo de la petición no es válido |
| 401 | Usuario o contraseña incorrectos, o un token que falta, no es válido o ha caducado |
| 403 | La cuenta es de otro usuario, o la transferencia no es tuya |
| 404 | La cuenta o la transferencia no existe |
| 409 | El nombre de usuario ya existe, u otra operación ha modificado la misma cuenta a la vez |
| 422 | Saldo insuficiente (importe + comisión) |

## Tests

Para ejecutar los tests necesitas Java 21. Docker tiene que estar arrancado, porque los tests de integración levantan un PostgreSQL real con Testcontainers. Los comandos son para Bash (en Windows, usa Git Bash). Cada servicio tiene sus propios tests:

```bash
cd accounts-service && ./mvnw verify
```

- **Unitarios** (JUnit 5 + Mockito): services, entidades, estrategias de comisión, y el publisher y el listener de Kafka. El test del publisher comprueba el JSON exacto que se envía a Kafka, y el del listener comprueba que ese mismo JSON crea las dos notificaciones.
- **Capa web** (`@WebMvcTest`): los controllers, con la configuración de seguridad real.
- **Seguridad** (`SecurityConfigTest`): en accounts-service y notifications-service, una petición sin token o con uno no válido recibe un 401.
- **Integración** (`@SpringBootTest` + Testcontainers). Incluye:
  - la misma `Idempotency-Key` enviada dos veces mueve el dinero una sola vez, y dos usuarios pueden usar la misma clave
  - dos hilos cargando la misma cuenta a la vez: solo uno lo consigue, y solo se guarda un evento en el outbox
  - un usuario no puede transferir desde la cuenta de otro, y el dinero no se mueve
  - cada usuario solo lista sus propias cuentas y sus propias notificaciones
  - el mismo evento recibido dos veces crea una sola notificación por usuario

Los tests usan sus propias claves RSA en `application-test.yaml`. La clave privada real solo está en `.env`, que no se sube al repositorio.

GitHub Actions ejecuta `mvn verify` en los cuatro servicios en cada push y cada pull request.

## Decisiones de diseño

- **`BigDecimal` para el dinero.** `double` no puede guardar valores como 0.1 de forma exacta. Los saldos son `NUMERIC(19,2)` en la base de datos.
- **Transferencias atómicas.** Toda la transferencia va en un único método `@Transactional`: o cambian las dos cuentas, o ninguna.
- **Idempotencia.** El cliente envía una `Idempotency-Key`. Si ese usuario ya usó la clave, el servicio devuelve la primera transferencia y no vuelve a mover el dinero. La clave es única por usuario, así que dos usuarios no pueden ver ni bloquear las transferencias del otro. Además, la pareja (usuario, clave) es `unique` en la base de datos, como segunda barrera.
- **Bloqueo optimista.** `Account` tiene un campo `@Version`. Si dos operaciones modifican la misma cuenta a la vez, una de ellas falla y la API devuelve 409.
- **Autenticación y autorización.** El JWT dice quién es el usuario; el servicio decide qué puede hacer. Cada cuenta guarda su dueño, que sale del token. Un usuario solo puede mover dinero desde sus propias cuentas y solo ve sus propios datos. Una transferencia la pueden ver quien la envía y quien la recibe. Cualquier otro recibe un 403.
- **Patrón Strategy para las comisiones.** `CommissionStrategy` tiene una implementación por tipo de transferencia: interna (sin comisión) y externa (1 %). Añadir un tipo nuevo es añadir una clase nueva, sin tocar `TransferService`.
- **API gateway.** Los clientes solo conocen una dirección, y en Docker Compose solo el gateway publica su puerto, así que nadie puede saltárselo. También sirve el Swagger de los tres servicios: su documentación dice que las peticiones van a `/`, así que Swagger las envía al gateway. El gateway reparte las peticiones por su ruta y no comprueba tokens: cada servicio comprueba el JWT y sus propios permisos, porque solo `accounts-service` sabe de quién es cada cuenta. Las direcciones de los servicios vienen de variables de entorno, así que el mismo gateway funciona desde el IDE y en Docker.
- **Kafka en lugar de una llamada REST.** Al principio, `accounts-service` llamaba a `notifications-service` por REST, protegido con Resilience4j (timeout, reintentos y circuit breaker). Después lo cambié por un evento de Kafka, para que la transferencia no dependa de que el otro servicio esté levantado.
- **Patrón Outbox.** Una transacción de la base de datos no puede incluir un mensaje enviado a Kafka. Por eso la transferencia no habla con Kafka: guarda un `OutboxEvent` en la misma transacción. Se guardan los dos, o ninguno. Una tarea programada (`@Scheduled`) lee los eventos pendientes cada 5 segundos, los envía a Kafka en orden y marca cada uno como enviado solo cuando Kafka lo confirma. Si Kafka está caído, los eventos esperan en la tabla y se envían cuando vuelve. No se pierde ningún evento.
- **Eventos que llevan sus datos.** El mensaje de Kafka es un JSON con el id de la transferencia y los nombres de usuario de quien envía y de quien recibe. `notifications-service` tiene todo lo que necesita, así que nunca llama a `accounts-service`. Cada servicio tiene su propia copia de la clase del evento: lo que tiene que coincidir es el JSON, no el código Java.
- **Consumidor idempotente.** El Outbox garantiza entrega "al menos una vez": si la aplicación se cae justo después de que Kafka confirme un evento, ese evento se envía otra vez. `notifications-service` ignora los eventos repetidos (`saveIfAbsent`), y además la pareja (transferencia, usuario) es `unique` en su tabla.
- **Un servicio de autenticación aparte.** `auth-service` es el único servicio que conoce a los usuarios y sus contraseñas. Las contraseñas se guardan como hash con BCrypt, nunca en texto plano. Un login fallido da el mismo mensaje tanto si el usuario existe como si no, así nadie puede descubrir qué nombres de usuario existen.
- **JWT firmado con RSA (RS256).** `auth-service` firma los tokens con una clave privada que solo tiene él. `accounts-service` y `notifications-service` los comprueban con la clave pública en un `JwtAuthenticationFilter`, que se ejecuta antes de cada petición. Con un secreto compartido, cualquier servicio que pudiera comprobar tokens podría también crearlos; con una clave pública, solo puede comprobarlos. La API no guarda sesiones: cada petición trae su token. En producción, la parte de identidad la llevaría normalmente una herramienta específica, como Keycloak.
- **Migraciones de base de datos con Flyway.** Las tablas las crean y las modifican scripts SQL versionados en `db/migration`, no Hibernate. Hibernate solo comprueba que las tablas coinciden con las entidades (`ddl-auto: validate`). Los tests de integración ejecutan los mismos scripts sobre un PostgreSQL real.
- **Una base de datos por servicio.** Cada microservicio tiene su propia base de datos PostgreSQL y sus propias migraciones de Flyway. Ningún servicio lee las tablas de otro.
- **Perfiles de Spring.** El perfil `dev` tiene la configuración de la base de datos local. Las credenciales y las claves vienen de variables de entorno, nunca del código.
