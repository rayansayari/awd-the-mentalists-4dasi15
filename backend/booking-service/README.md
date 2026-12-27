# Booking Service

Réservations, historique des statuts et planning.

| | |
|---|---|
| **Responsable** | Emna Jbari |
| **Port** | 8084 |
| **Base de données** | booking_db |

La conception détaillée (données, endpoints, événements) est décrite dans [le rapport technique](../../docs/rapport/Rapport_Technique.md).

## Sécurité et prix

Toutes les routes exigent un jeton du User Service (`Authorization: Bearer <token>`), sinon 401. `JWT_SECRET` doit être identique à celui du User Service.

| Opération | Qui |
|---|---|
| `GET /api/bookings` | ADMIN |
| `POST /api/bookings` | le client, pour lui-même |
| `GET /api/bookings/{id}`, `PATCH …/{id}/cancel` | le client, le prestataire de la réservation |
| `GET …/client/{clientId}` et `/planning` | le client lui-même |
| `GET …/provider/{providerId}` et `/planning` | le prestataire lui-même |
| `PUT …/{id}` | le client (déplacer, annuler) ; le prestataire (tous les statuts) |
| `PATCH …/{id}/complete` | le prestataire |

L'ADMIN a accès à tout. Les autres reçoivent 403.

Le prix vient toujours du Service Catalogue. `totalPrice` est encore accepté dans les requêtes, mais ignoré. Le prix convenu est conservé si la réservation est déplacée ; la prestation ne peut plus être changée après la confirmation.
