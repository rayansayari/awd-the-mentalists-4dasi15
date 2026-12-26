# Review Service

Notes, commentaires et moyenne des professionnels.

| | |
|---|---|
| **Responsable** | Fares Ben Kheder |
| **Port** | 8086 |
| **Base de données** | review_db |

La conception détaillée (données, endpoints) est décrite dans [le rapport technique](../../docs/rapport/Rapport_Technique.md).

## Fonctionnement

- À la réception de `booking.completed` (RabbitMQ), la réservation est enregistrée comme évaluable (`ReviewableBooking`). Aucun avis n'est créé automatiquement.
- Si l'événement n'a pas été reçu, le service interroge en secours le **Booking Service** en REST (`GET /api/bookings/{id}`, URL `booking.service.url`). À désactiver avec `BOOKING_REST_FALLBACK_ENABLED=false` dès que le Booking Service publie réellement `booking.completed`.
- Un client ne peut publier qu'**un seul avis par réservation**, avec une note de 1 à 5, uniquement sur **sa** réservation terminée.
- À chaque avis publié, modifié, masqué ou supprimé, la note moyenne du professionnel (`ProviderRatingSummary`, avis `PUBLISHED` uniquement) est recalculée.
- Si l'événement n'a pas été reçu et que le Booking Service est injoignable, la publication d'un avis et la vérification d'éligibilité répondent **503**.
- Si la moyenne a changé, `review.rating-updated` est publié après le commit. Si RabbitMQ est arrêté, l'avis est conservé et l'échec est journalisé (l'événement n'est pas renvoyé plus tard).

## Événements RabbitMQ

| Élément | Nom |
|---|---|
| Exchange (topic, durable) | `awd.events` |
| Routing key consommée | `booking.completed` |
| File de consommation | `review.booking-completed.queue` |
| File d'erreur (après 3 tentatives) | `review.booking-completed.dlq` |
| Routing key publiée | `review.rating-updated` |
| File de suivi (100 derniers événements) | `review.events.trace` |

La file de suivi garde une copie des événements reçus et publiés, pour les voir avec **Get messages** sur `http://localhost:15672`. Elle est créée au démarrage ; `REVIEW_EVENTS_TRACE_ENABLED=false` la désactive (la file déjà créée se supprime à la main).

La file recevant `review.rating-updated` doit être déclarée par le Provider Service.

```json
// booking.completed (reçu)
{ "eventId": "evt-601", "eventType": "BookingCompleted",
  "data": { "bookingId": 42, "clientId": 7, "providerId": 15, "serviceId": 3, "status": "COMPLETED" } }

// review.rating-updated (publié)
{ "eventId": "evt-701", "eventType": "ReviewRatingUpdated",
  "data": { "providerId": 15, "averageRating": 4.60, "ratingCount": 23 } }
```

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| POST | `/api/reviews` | Publier un avis | 201, 400, 401, 403, 409, 503 |
| GET | `/api/reviews/{id}` | Consulter un avis | 200, 404 |
| GET | `/api/reviews/provider/{providerId}` | Avis d'un professionnel | 200, 404 |
| GET | `/api/reviews/provider/{providerId}/summary` | Note moyenne et nombre d'avis | 200, 404 |
| GET | `/api/reviews/client/{clientId}` | Avis publiés par un client | 200, 401, 403 |
| GET | `/api/reviews/booking/{bookingId}/eligibility` | Une réservation peut-elle être évaluée ? | 200, 401, 404, 503 |
| PUT | `/api/reviews/{id}` | Modifier son avis | 200, 400, 401, 403, 404 |
| DELETE | `/api/reviews/{id}` | Supprimer un avis (statut DELETED) | 204, 401, 403, 404 |
| PATCH | `/api/reviews/{id}/hide` | Masquer un avis (Admin, statut HIDDEN) | 200, 401, 403, 404 |

### Identité de l'utilisateur

Le JWT est validé par l'API Gateway. Le Review Service lit l'identité dans les en-têtes transmis par la Gateway :

- `X-User-Id` : identifiant de l'utilisateur (le `clientId` d'un avis vient de là, jamais du corps de la requête) ;
- `X-User-Role` : `CLIENT`, `PROVIDER` ou `ADMIN`.

Pour tester avec Postman avant que la Gateway ne les ajoute, envoyer ces deux en-têtes à la main.

## Lancer le service

Prérequis : MariaDB/XAMPP (`localhost:3306`, base `review_db`, utilisateur `root`), RabbitMQ (`localhost:5672`, variables `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`) et Eureka (`localhost:8761`) démarrés.

```bash
cd backend/review-service
mvn spring-boot:run
```

Tests (sans MySQL, RabbitMQ ni Eureka) : `mvn test`.

### Avec Docker

Créer d'abord `backend/.env` (ignoré par Git), commun à tous les services :

```properties
DB_USERNAME=awd
DB_PASSWORD=<mot de passe>
DB_ROOT_PASSWORD=<mot de passe root>
JWT_SECRET=<clé Base64 commune à l'équipe>
```

```bash
cd backend
docker compose up -d --build review-service
docker compose logs -f review-service
```

MySQL, RabbitMQ et Eureka démarrent automatiquement avant le Review Service ; la base `review_db` est créée au premier lancement.

## Route à ajouter dans l'API Gateway

```properties
# Route review-service
spring.cloud.gateway.routes[3].id=review-service
spring.cloud.gateway.routes[3].uri=http://localhost:8086
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/reviews/**
```
