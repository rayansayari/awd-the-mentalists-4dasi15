# Notification Service (`notification-service`)

Spring Boot (Java 17) microservice for the **RE'SERV** service-booking platform.  
It provides the notification REST API, persistence layer (MySQL / JPA), and Eureka service discovery registration. It also creates notifications from the RabbitMQ events of the User, Booking and Payment services. External delivery providers (SMTP/push) are left for future integration.

---

## Tech Stack

- **Java**: 17
- **Spring Boot**: 4.2.0 (`spring-boot-starter-webmvc`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`)
- **Spring Cloud**: 2026.0.0 (`spring-cloud-starter-netflix-eureka-client`)
- **Database**: MySQL (`notification_db`) in runtime, H2 (MySQL mode) in tests
- **Build Tool**: Maven Wrapper (`./mvnw`)

---

## Project Structure

```text
src/
├── main/
│   ├── java/com/awd/monolith/notification/
│   │   ├── NotificationApplication.java
│   │   ├── config/
│   │   │   └── DiscoveryConfig.java
│   │   ├── controller/
│   │   │   └── NotificationController.java
│   │   ├── dto/
│   │   │   ├── ErrorResponse.java
│   │   │   ├── NotificationResponse.java
│   │   │   └── SendNotificationRequest.java
│   │   ├── entity/
│   │   │   ├── Notification.java
│   │   │   ├── NotificationLog.java
│   │   │   ├── NotificationStatus.java
│   │   │   ├── NotificationTemplate.java
│   │   │   └── NotificationType.java
│   │   ├── exception/
│   │   │   ├── GlobalExceptionHandler.java
│   │   │   └── ResourceNotFoundException.java
│   │   ├── repository/
│   │   │   ├── NotificationLogRepository.java
│   │   │   ├── NotificationRepository.java
│   │   │   └── NotificationTemplateRepository.java
│   │   └── service/
│   │       ├── NotificationService.java
│   │       └── NotificationServiceImpl.java
│   └── resources/
│       └── application.yml
└── test/
    ├── java/com/awd/monolith/notification/
    │   ├── NotificationApplicationTests.java
    │   ├── NotificationIntegrationTest.java
    │   ├── controller/
    │   │   └── NotificationControllerTest.java
    │   └── service/
    │       └── NotificationServiceImplTest.java
    └── resources/
        └── application.yml
postman/
└── notification-service.postman_collection.json
```

---

## Data Model

### `Notification` (`notifications` table)
Indexed on `user_id` (`idx_notifications_user_id`) and `(user_id, status)` (`idx_notifications_user_status`).

| Field | Type | Constraints / Behavior |
|---|---|---|
| `id` | `Long` | Primary key, auto-generated (`IDENTITY`) |
| `userId` | `Long` | Required (`user_id`, not null) |
| `title` | `String` | Required, max 255 chars |
| `message` | `String` | Required (`TEXT`) |
| `type` | `NotificationType` | Required (`EMAIL`, `SYSTEM`) |
| `status` | `NotificationStatus` | Required (`PENDING`, `SENT`, `FAILED`, `READ`), defaults to `PENDING` |
| `createdAt` | `LocalDateTime` | Auto-set on persist, non-updatable |
| `sentAt` | `LocalDateTime` | Nullable, set by `send()` |

Domain helper methods:
- `send()` — transitions `status` to `SENT` and sets `sentAt` if not already set.
- `markAsRead()` — transitions `status` to `READ`.

### Supporting Entities
- **`NotificationLog` (`notification_logs`)**: `id`, `notificationId`, `channel`, `result`, `attemptedAt` (records `"SENT_STUB"` on `sendNotification`).
- **`NotificationTemplate` (`notification_templates`)**: `id`, `name` (unique, max 100), `subject` (max 255), `content` (`TEXT`).

---

## REST API Reference

Base path: `/api/notifications` (default port `8087`)

Every endpoint needs the JWT of the User Service (`Authorization: Bearer <accessToken>`):
- no token, or an invalid or expired one: `401 Unauthorized`;
- a user only reaches their own notifications, otherwise `403 Forbidden`;
- an `ADMIN` reaches everything. `POST /send` and `GET /api/notifications` are for `ADMIN` only.

| Method | Endpoint | Description | Status Codes |
|---|---|---|---|
| `POST` | `/api/notifications/send` | Create and stub-send a notification + audit log | `202 Accepted`, `400 Bad Request` |
| `GET` | `/api/notifications` | List the notifications of all users (`ADMIN`) | `200 OK` |
| `GET` | `/api/notifications/user/{userId}` | List all notifications for a user (newest first) | `200 OK`, `404 Not Found` |
| `GET` | `/api/notifications/{id}` | Get a single notification by ID | `200 OK`, `404 Not Found` |
| `GET` | `/api/notifications/user/{userId}/unread` | List unread notifications (`status != READ`) for a user | `200 OK` |
| `GET` | `/api/notifications/user/{userId}/unread-count` | Count unread notifications: `{"userId": 7, "unreadCount": 2}` | `200 OK` |
| `PATCH`, `PUT` | `/api/notifications/{id}/read` | Mark a notification as `READ` | `200 OK`, `404 Not Found` |
| `PATCH` | `/api/notifications/user/{userId}/read-all` | Mark all notifications of a user as `READ` | `200 OK` |
| `DELETE` | `/api/notifications/{id}` | Delete a notification and its log | `204 No Content`, `404 Not Found` |

Notifications created from an event also have `category` (e.g. `BOOKING_CONFIRMED`), `referenceId` (booking id) and `readAt`. Through the API Gateway, use the same paths on port `9090`.

### Request / Response Examples

#### `POST /api/notifications/send`
Request body (`SendNotificationRequest`):
```json
{
  "userId": 1001,
  "title": "Booking Confirmed",
  "message": "Your booking #104 has been confirmed.",
  "type": "SYSTEM"
}
```
Validation rules:
- `userId`: required, positive (`> 0`)
- `title`: required, non-blank, max 255 characters
- `message`: required, non-blank
- `type`: required (`EMAIL` or `SYSTEM`)

Response (`202 Accepted`, `NotificationResponse`):
```json
{
  "id": 1,
  "userId": 1001,
  "title": "Booking Confirmed",
  "message": "Your booking #104 has been confirmed.",
  "type": "SYSTEM",
  "status": "SENT",
  "createdAt": "2026-11-30T00:01:20.123",
  "sentAt": "2026-11-30T00:01:20.123"
}
```

#### Error Response (`400 Bad Request` / `404 Not Found`)
Handled by `GlobalExceptionHandler` using `ErrorResponse`:
```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/notifications/send",
  "timestamp": "2026-11-30T00:01:20.123",
  "fieldErrors": {
    "userId": "userId must be positive",
    "title": "title is required"
  }
}
```

---

## RabbitMQ Events

| Exchange | Queue | Events |
|---|---|---|
| `awd.events` (topic) | `notification.events.queue` (`booking.*`, `payment.*`) | `BookingCreated`, `BookingConfirmed`, `BookingCancelled` (client and professional); `BookingCompleted`, `PaymentSucceeded`, `PaymentFailed`, `PaymentRefunded` (client) |
| `user.events.exchange` (fanout) | `notification.user-events.queue` | `USER_CREATED` (welcome message) |

- **Professional**: events carry a `providerId`, which is not a user id. The user is read from the Provider Service (`GET /api/providers/{id}/booking-info`).
- **Duplicates**: a user is notified only once per `eventId`.
- **Errors**: 3 retries, then the message goes to `notification.events.dlq`.

---

## Configuration & Environment Variables

Main configuration lives in `src/main/resources/application.yml` and imports an optional `.env` file from the working directory (`spring.config.import: optional:file:.env[.properties]`).

| Environment Variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8087` | HTTP server port |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/notification_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | MySQL JDBC URL |
| `DB_USERNAME` | `root` | Database username |
| `DB_PASSWORD` | `""` | Database password |
| `JPA_DDL_AUTO` | `update` | Hibernate DDL mode |
| `JPA_SHOW_SQL` | `false` | Log SQL statements |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` | RabbitMQ broker |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `guest` / `guest` | RabbitMQ credentials |
| `PROVIDER_SERVICE_URL` | `http://localhost:8083` | Provider Service base URL |
| `JWT_SECRET` | same as `user-service` | Secret of the JWT, must be identical in `user-service` |
| `EUREKA_ENABLED` | `true` | Enable/disable Eureka client |
| `EUREKA_REGISTER` | `true` | Register instance with Eureka |
| `EUREKA_FETCH_REGISTRY` | `true` | Fetch Eureka service registry |
| `EUREKA_URI` | `http://localhost:8761/eureka` | Eureka server `defaultZone` URL |

---

## Running & Testing

### Start Locally
Run from `backend/notification-service/notification/`:
```bash
./mvnw spring-boot:run
```
Ensure MySQL and RabbitMQ are running (and Eureka Server on `:8761`, or set `EUREKA_ENABLED=false` for standalone testing).

### Run Automated Tests
Tests use `src/test/resources/application.yml` (H2 in-memory database in MySQL mode, Eureka disabled):
```bash
./mvnw test
```
Test suites:
- `NotificationControllerTest` (`@WebMvcTest` — 10 tests covering all endpoints and `202`/`200`/`400`/`404` status codes)
- `NotificationServiceImplTest` (6 unit tests with Mockito)
- `NotificationIntegrationTest` (`@SpringBootTest` + `MockMvc` end-to-end persistence & audit log test)
- `EventNotificationHandlerTest` (11 unit tests: recipients and text of each event)
- `EventNotificationIntegrationTest` (duplicates, retry, read-all and delete)
- `NotificationSecurityTest` (`401`, `403`, owner and admin access with real tokens)
- `NotificationApplicationTests` (context load smoke test)

### Postman Tests
Import `postman/notification-service.postman_collection.json` into Postman and run the collection against `http://localhost:8087` (11 requests with automated `pm.test` assertions).

---

## Extension Points (Next Steps)
- **Channel Dispatchers**: Introduce channel strategy beans (`EMAIL`, `SYSTEM`) behind `NotificationServiceImpl` to replace the `"SENT_STUB"` dispatch and record delivery outcomes in `NotificationLog`.
