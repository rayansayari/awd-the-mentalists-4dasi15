# User Service & RabbitMQ Event Integration

This document describes how **user-service** publishes user lifecycle events to **RabbitMQ** and how downstream microservices consume them in the **RE'SERV** platform.

---

## 1. Architecture Overview

`user-service` publishes each user lifecycle event **once** to a durable RabbitMQ fanout exchange (`user.events.exchange`). RabbitMQ automatically broadcasts a copy of the message to every bound service queue.

```
                   ┌──────────────────────────┐
                   │       user-service       │
                   │  (port 8081 / MySQL DB)  │
                   └────────────┬─────────────┘
                                │ publishes once (JSON)
                                ▼
                   ┌──────────────────────────┐
                   │  user.events.exchange    │
                   │     (type: fanout)       │
                   └──┬───┬──────┬──────┬───┬─┘
                      │   │      │      │   │
        ┌─────────────┘   │      │      │   └─────────────┐
        ▼                 ▼      ▼      ▼                 ▼
┌───────────────┐ ┌──────────┐ ┌───────┐ ┌──────────┐ ┌──────────┐
│ booking       │ │catalogue │ │payment│ │ provider │ │  review  │
│.user-events   │ │.user-    │ │.user- │ │.user-    │ │.user-    │
│.queue         │ │events    │ │events │ │events    │ │events    │
└───────────────┘ │.queue    │ │.queue │ │.queue    │ │.queue    │
                  └──────────┘ └───────┘ └──────────┘ └──────────┘
```

> **Note:** `notification-service` is intentionally excluded and has no queue bound to `user.events.exchange`.

---

## 2. Event Triggers

Events are emitted via Spring's `ApplicationEventPublisher` and forwarded to RabbitMQ by [`UserEventPublisher`](../backend/user-service/user/src/main/java/com/awd/monolith/user/event/UserEventPublisher.java) **after the database transaction commits** (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`):

| Action | Service Method | Event Type |
|---|---|---|
| User registered | `AuthService.register(...)` | `USER_CREATED` |
| User profile updated | `UserService.update(...)` | `USER_UPDATED` |
| User role changed | `UserService.changeRole(...)` | `USER_UPDATED` |
| User deleted | `UserService.delete(...)` | `USER_DELETED` |

---

## 3. Message Schema

Defined by [`UserEventType`](../backend/user-service/user/src/main/java/com/awd/monolith/user/event/UserEventType.java) and [`UserEventMessage`](../backend/user-service/user/src/main/java/com/awd/monolith/user/event/UserEventMessage.java).

### Fields

| Field | Type | Description |
|---|---|---|
| `eventId` | `String` (UUID) | Unique identifier per event (use for consumer idempotency) |
| `eventType` | `UserEventType` | `USER_CREATED`, `USER_UPDATED`, or `USER_DELETED` |
| `occurredAt` | `Instant` (ISO-8601 UTC) | Timestamp when the event was created |
| `userId` | `Long` | User ID |
| `name` | `String` | User first name |
| `lastname` | `String` | User last name |
| `email` | `String` | Normalized user email |
| `role` | `Role` | `CLIENT`, `PROVIDER`, or `ADMIN` |
| `imageUrl` | `String` (nullable) | Profile image URL |

> `passwordHash` is **never** included in event payloads.

### Example JSON Payload

```json
{
  "eventId": "754a66fd-29f3-4b28-a637-eebf60ef529b",
  "eventType": "USER_CREATED",
  "occurredAt": "2026-12-22T15:08:28.123456Z",
  "userId": 1,
  "name": "John",
  "lastname": "Doe",
  "email": "john.doe@example.com",
  "role": "CLIENT",
  "imageUrl": "https://cdn.example.com/avatar.png"
}
```

---

## 4. RabbitMQ Configuration

RabbitMQ topology is separated from the application code and provisioned directly by the broker at startup:

- [`backend/rabbitmq/rabbitmq.conf`](../backend/rabbitmq/rabbitmq.conf): Loads definitions on startup via `management.load_definitions = /etc/rabbitmq/definitions.json`.
- [`backend/rabbitmq/definitions.json`](../backend/rabbitmq/definitions.json): Declares:
  - **Exchange**: `user.events.exchange` (`fanout`, `durable: true`)
  - **Queues** (`durable: true`):
    - `booking.user-events.queue`
    - `catalogue.user-events.queue`
    - `payment.user-events.queue`
    - `provider.user-events.queue`
    - `review.user-events.queue`
  - **Bindings**: Each of the 5 queues bound to `user.events.exchange`.

Inside `user-service`, [`RabbitMQConfig`](../backend/user-service/user/src/main/java/com/awd/monolith/user/config/RabbitMQConfig.java) only configures `JacksonJsonMessageConverter` and `RabbitTemplate`.

---

## 5. Docker Compose Setup

Both `rabbitmq` and `user-service` (along with `mysql`) are defined in [`backend/docker-compose.yml`](../backend/docker-compose.yml).

### Ports
- **User Service**: `8081`
- **MySQL**: `3306` (`127.0.0.1:3306`)
- **RabbitMQ AMQP**: `5672`
- **RabbitMQ Management UI**: `15672` (`http://localhost:15672`)

### Environment Variables (`backend/.env`)

```dotenv
DB_USERNAME=aymen
DB_PASSWORD=Aymen@fkir123
DB_ROOT_PASSWORD=Root@fkir123
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest
```

### Running the Stack

```bash
cd backend
docker compose up -d --build
```

Verify RabbitMQ topology in the Management UI (`http://localhost:15672`) under **Exchanges** (`user.events.exchange`) and **Queues and Streams**.

---

## 6. Consuming Events in Other Services

Each downstream service should listen on its own dedicated queue (for example, `booking-service` listens on `booking.user-events.queue`):

```java
@RabbitListener(queues = "booking.user-events.queue")
public void handleUserEvent(UserEventMessage event) {
    // 1. Check event.eventId() for idempotency
    // 2. Switch on event.eventType(): USER_CREATED, USER_UPDATED, USER_DELETED
}
```
