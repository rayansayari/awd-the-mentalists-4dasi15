# Payment Service

Paiements, remboursements et factures.

| | |
|---|---|
| **Responsable** | Youssef Gomri |
| **Port** | 8085 |
| **Base de données** | payment_db |

La conception détaillée (données, endpoints, événements) est décrite dans [le rapport technique](../../docs/rapport/Rapport_Technique.md).

## Sécurité

Toutes les routes exigent un jeton du User Service (`Authorization: Bearer <token>`), sinon 401. `JWT_SECRET` doit être identique à celui du User Service. Swagger reste public : coller le jeton avec le bouton « Authorize ».

| Opération | Qui |
|---|---|
| `GET /api/payments` | ADMIN |
| `POST /api/payments` | le client de la réservation |
| Lire un paiement, sa facture, ses remboursements | le client, le prestataire de la réservation |
| `GET …/client/{clientId}` | le client lui-même |
| Modifier, supprimer, rembourser | le client du paiement |

L'ADMIN a accès à tout. Les autres reçoivent 403.

`amount` doit être égal au prix de la réservation, sinon 400. Le client et le prestataire enregistrés sont ceux de la réservation.
