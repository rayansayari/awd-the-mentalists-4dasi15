# Review Service

Notes, commentaires et moyenne des professionnels.

| | |
|---|---|
| **Responsable** | Fares Ben Kheder |
| **Port** | 8086 |
| **Base de données** | review_db |

La conception détaillée (données, endpoints) est décrite dans [le rapport technique](../../docs/rapport/Rapport_Technique.md).

## Fonctionnement

- Pour publier un avis, le service interroge le **Booking Service** en REST (`GET /api/bookings/{id}`, URL configurée par `booking.service.url`, par défaut `http://localhost:8084`). L'avis n'est accepté que si la réservation a le statut `COMPLETED`.
- Un client ne peut publier qu'**un seul avis par réservation**, avec une note de 1 à 5, uniquement sur **sa** réservation terminée.
- À chaque avis publié, modifié, masqué ou supprimé, la note moyenne du professionnel (`ProviderRatingSummary`, avis `PUBLISHED` uniquement) est recalculée.
- Si le Booking Service est arrêté ou injoignable, la publication d'un avis et la vérification d'éligibilité répondent **503**.
- Aucun broker de messages (pas de RabbitMQ) : la communication est uniquement synchrone en REST.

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

Prérequis : MariaDB/XAMPP (`localhost:3306`, base `review_db`, utilisateur `root`), Eureka (`localhost:8761`) et, pour publier un avis, le Booking Service (`localhost:8084`) démarrés.

```bash
cd backend/review-service
mvn spring-boot:run
```

## Route à ajouter dans l'API Gateway

```properties
# Route review-service
spring.cloud.gateway.routes[3].id=review-service
spring.cloud.gateway.routes[3].uri=http://localhost:8086
spring.cloud.gateway.routes[3].predicates[0]=Path=/api/reviews/**
```
