# API Gateway (Spring Cloud Gateway)

Point d'entrée unique : routage, validation du JWT, contrôle d'accès par rôle.

| | |
|---|---|
| **Responsable** | Toute l'équipe |
| **Port** | 9090 |
| **Base de données** | — |

## Routes

| Chemin | Service (nom Eureka) |
|---|---|
| `/api/v1/auth/**`, `/api/v1/users/**` | `user-service` |
| `/api/services/**`, `/api/categories/**` | `catalogue-service` |
| `/api/providers/**`, `/api/skills/**` | `provider-service` |
| `/api/bookings/**` | `booking-service` |
| `/api/payments/**` | `payment-service` |
| `/api/reviews/**` | `review-service` |
| `/api/notifications/**` | `notification-service` |

La conception détaillée (données, endpoints, événements) est décrite dans [le rapport technique](../../docs/rapport/Rapport_Technique.md).
