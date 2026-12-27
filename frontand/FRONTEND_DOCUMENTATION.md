# Documentation du frontend ServiceHub

Pour installer et lancer l'application, voir [README.md](README.md).

1. [Principes](#1-principes)
2. [Architecture](#2-architecture)
3. [Routes](#3-routes)
4. [Authentification et rôles](#4-authentification-et-rôles)
5. [Services d'API](#5-services-dapi)
6. [Parcours qui traversent plusieurs microservices](#6-parcours-qui-traversent-plusieurs-microservices)
7. [Gestion des erreurs](#7-gestion-des-erreurs)
8. [Interface](#8-interface)
9. [Tests](#9-tests)
10. [Ce que le backend ne permet pas](#10-ce-que-le-backend-ne-permet-pas)

## 1. Principes

- **Une seule adresse.** Le navigateur appelle uniquement l'API Gateway (`http://localhost:9090`). Aucun port de microservice n'apparaît dans le code.
- **Le backend décide.** Le frontend cache les actions interdites pour le confort, mais ne remplace aucun contrôle du backend.
- **Aucune donnée fictive.** Tout ce qui s'affiche vient de l'API. Les données de test sont limitées aux fichiers `*.spec.ts` et à `src/app/testing`.
- **RabbitMQ reste côté backend.** Le frontend ne déclenche ni confirmation, ni remboursement automatique, ni notification : il relit l'API jusqu'à voir le résultat.

## 2. Architecture

Angular 21, TypeScript strict, composants autonomes (sans `NgModule`), signaux, détection de changement `OnPush` sans Zone.js, SCSS.

```text
src/
├── environments/          Adresse de la Gateway
├── styles/                Couleurs, typographie, boutons, formulaires, mise en page
└── app/
    ├── app.config.ts      Routeur, HttpClient et intercepteurs, langue française
    ├── app.routes.ts      Routes publiques et entrée des trois espaces
    ├── core/
    │   ├── models/        Types des requêtes et des réponses de l'API
    │   ├── services/      Un service par API, session, thème, messages, notifications
    │   ├── interceptors/  Jeton JWT, format unique des erreurs
    │   ├── guards/        Accès selon la connexion et le rôle
    │   └── utils/         Dates, créneaux, JWT, statistiques, chargement
    ├── shared/            Composants, directives et formats réutilisés
    ├── layouts/           Page publique, et espaces client, prestataire, admin
    ├── features/          Une page ou un groupe de pages par domaine
    └── testing/           Données des tests unitaires
```

Chaque page est chargée à la demande. `core/utils/loader.ts` donne à toutes les pages le même comportement : squelette pendant le chargement, message et bouton « Réessayer » en cas d'erreur.

## 3. Routes

### Publiques

| Route | Page |
|---|---|
| `/` | Accueil |
| `/catalogue`, `/catalogue/:id` | Services proposés, détail d'un service |
| `/connexion`, `/inscription` | Réservées aux visiteurs non connectés |
| `/acces-refuse` | Page 403 |
| `**` | Page 404 |

### Espace client, `/client` (rôle `CLIENT`)

| Route | Page |
|---|---|
| `/client` | Tableau de bord |
| `catalogue`, `catalogue/:id` | Catalogue |
| `prestataires`, `prestataires/:id` | Prestataires et profil public |
| `reserver/:serviceId?prestataire=` | Choix du prestataire, du jour et de l'heure |
| `reservations`, `reservations/:id` | Réservations, détail, changement de créneau, annulation |
| `reservations/:id/payer` | Paiement |
| `paiements`, `paiements/:id` | Paiements, facture, remboursements |
| `avis` | Avis à donner et avis publiés |
| `notifications`, `profil` | Notifications, compte et mot de passe |

### Espace prestataire, `/prestataire` (rôle `PROVIDER`)

| Route | Page |
|---|---|
| `/prestataire` | Tableau de bord |
| `reservations`, `reservations/:id` | Accepter, refuser, terminer, déplacer, annuler |
| `planning` | Semaine |
| `fiche` | Profil professionnel, compétences, zones, disponibilités |
| `avis` | Avis reçus |
| `notifications`, `profil` | Notifications, compte et mot de passe |

### Espace administrateur, `/admin` (rôle `ADMIN`)

| Route | Page |
|---|---|
| `/admin` | Vue d'ensemble et graphiques |
| `utilisateurs` | Liste, modification, rôle, suppression |
| `prestataires`, `prestataires/:id` | Création, activation, suspension, édition de la fiche |
| `services`, `categories`, `competences` | Gestion du catalogue et des compétences |
| `reservations`, `reservations/:id` | Toutes les réservations |
| `paiements`, `paiements/:id` | Tous les paiements, remboursement total ou partiel |
| `avis` | Modération par prestataire |
| `envois` | Notifications envoyées, envoi d'un message |
| `notifications`, `profil` | Notifications, compte et mot de passe |

## 4. Authentification et rôles

- `login` et `register` renvoient un jeton d'accès (15 minutes), un jeton de rafraîchissement (7 jours) et l'utilisateur.
- Le rôle est lu dans le claim `role` du jeton d'accès : `CLIENT`, `PROVIDER` ou `ADMIN`.
- La session est gardée dans `sessionStorage`, ou dans `localStorage` si « Rester connecté » est coché.
- `authInterceptor` ajoute `Authorization: Bearer …` aux requêtes vers la Gateway. Un jeton expiré est renouvelé avant l'envoi, ou une fois après un 401.
- Le backend révoque le jeton de rafraîchissement à chaque usage. Les requêtes simultanées et les onglets partagent donc un seul renouvellement.
- Si le renouvellement est refusé, la session se ferme et la page de connexion garde l'adresse demandée (`?retour=`).
- `roleGuard` protège chaque espace, `guestGuard` protège la connexion et l'inscription.

## 5. Services d'API

Les chemins sont relatifs à `http://localhost:9090`. Ils sont tous définis dans `core/services/api-base.ts`.

| Service Angular | Microservice | Chemins |
|---|---|---|
| `AuthService` | User | `POST /api/v1/auth/login`, `register`, `refresh`, `logout`, `logout-all` |
| `UserApi` | User | `/api/v1/users`, `/me`, `/{id}`, `/{id}/password`, `/{id}/role` |
| `CatalogueApi` | Catalogue | `/api/services`, `/api/categories` |
| `ProviderApi` | Provider | `/api/providers` (profil, compétences, zones, disponibilités, activation), `/api/skills` |
| `BookingApi` | Booking | `/api/bookings`, `/client/{id}`, `/provider/{id}`, `/provider/{id}/planning`, `/{id}/cancel`, `/{id}/complete` |
| `PaymentApi` | Payment | `/api/payments`, par client, par réservation, remboursements, facture |
| `ReviewApi` | Review | `/api/reviews`, `/provider/{id}`, `/provider/{id}/summary`, `/client/{id}`, `/booking/{id}/eligibility`, `/{id}/hide` |
| `NotificationApi` | Notification | `/api/notifications`, `/user/{id}`, `/user/{id}/unread-count`, `/{id}/read`, `/user/{id}/read-all`, `/send` |

Particularités du backend prises en compte :

- Le Review Service attend les en-têtes `X-User-Id` et `X-User-Role` en plus du jeton.
- Les avis d'un prestataire et les notifications d'un utilisateur renvoient 404 quand il n'y en a aucun : le frontend affiche une liste vide.
- Modifier le statut d'une réservation exige de renvoyer la date et les heures.
- Les horodatages arrivent sans fuseau, à l'heure de Tunis (`TZ` dans `docker-compose.yml`). `parseTimestamp` les lit ainsi, quel que soit le réglage de l'ordinateur. Changer `APP_TIMEZONE` demande donc de changer aussi `core/utils/date.ts`.
- L'identifiant de la fiche prestataire est différent de l'identifiant de l'utilisateur. `MyProvider` fait le lien avec `/api/providers/by-user/{userId}`.

## 6. Parcours qui traversent plusieurs microservices

### Réserver et payer

```text
Client                  Gateway        Booking        Payment        Notification
  │ POST /api/bookings ───▶ ─────────────▶ PENDING
  │                                          └── événement ─────────────▶ notification
  │ POST /api/payments ───▶ ────────────────────────────▶ SUCCEEDED
  │                                       CONFIRMED ◀── événement ──▶ notification
  │ GET /api/bookings/{id} (chaque seconde) ──▶ CONFIRMED
```

1. La création vérifie le prestataire et le service. Le prix est fixé par le backend. Un créneau déjà pris renvoie 409.
2. La page affiche « Paiement accepté » seulement après la réponse du Payment Service, puis « réservation confirmée » seulement quand le Booking Service l'a enregistré.
3. Si le paiement est refusé (402), le Booking Service annule la réservation. La page le suit et propose de réserver à nouveau.
4. Une clé d'idempotence accompagne chaque paiement : rejouer la demande après une coupure réseau ne paie pas deux fois.

Le paiement est traité par le Payment Service du projet, sans banque réelle. Aucun numéro de carte n'est demandé. Un montant supérieur à 10 000 est refusé, ce qui permet de tester le refus.

### Annuler une réservation payée

Le Booking Service publie l'annulation et le Payment Service rembourse. La page relit le paiement pendant dix secondes au plus et affiche « Remboursement en cours… ».

### Donner un avis

Possible uniquement quand la réservation est terminée. Le Review Service vérifie l'éligibilité auprès du Booking Service. Une réservation accepte un seul avis, même après suppression.

### Notifications

Elles sont créées par le Notification Service à partir des événements RabbitMQ. La cloche relit le nombre de messages non lus toutes les 30 secondes.

## 7. Gestion des erreurs

`errorInterceptor` transforme chaque erreur en `ApiError` (code, message, erreurs par champ), quel que soit le microservice : les noms `validationErrors`, `details` et `fieldErrors` sont tous reconnus.

| Code | Comportement |
|---|---|
| 0 | Gateway injoignable, bouton « Réessayer » |
| 400 | Message sous chaque champ concerné |
| 401 | Renouvellement du jeton, sinon retour à la connexion |
| 402 | Paiement refusé, avec le motif du backend |
| 403, 404 | Message dans la page, ou page dédiée |
| 409 | Conflit expliqué : créneau pris, e-mail déjà utilisé, élément encore utilisé |
| 429 | Demande de patienter une minute |
| 500 à 504 | Message clair, bouton « Réessayer », aucun détail technique |

## 8. Interface

- Thèmes clair et sombre, mémorisés.
- Affichage adapté au mobile, à la tablette et à l'ordinateur : le menu devient un panneau et les tableaux deviennent des fiches.
- Les graphiques ont une infobulle et une version en tableau.
- Navigation au clavier, focus visible, animations réduites si le système le demande.

## 9. Tests

```bash
npm test -- --watch=false
npm run build
```

Les tests unitaires couvrent la session et le renouvellement du jeton, les adresses appelées, les gardes de route, les règles de réservation, la page de paiement, les dates et créneaux, et les graphiques.

## 10. Ce que le backend ne permet pas

Rien n'a été inventé ni contourné. Voici les manques constatés et leur effet dans l'application.

| Manque | Effet dans l'application | Ajout possible |
|---|---|---|
| Un prestataire ne peut pas lire le nom de ses clients | Affichage « Client n° 8 » | Nom du client dans la réponse du Booking Service |
| Un client ne peut pas connaître les créneaux déjà réservés | Le conflit apparaît à l'envoi (409) | Liste des créneaux occupés, sans donnée personnelle |
| Pas de liste des paiements par prestataire | Le tableau de bord prestataire s'appuie sur les réservations | `GET /api/payments/provider/{id}` |
| Pas de liste globale des avis, ni des avis masqués | Modération prestataire par prestataire | `GET /api/reviews` pour l'administrateur |
| Un avis masqué ne peut plus être affiché | L'application prévient avant de masquer | Action inverse de `hide` |
| Le nom de l'auteur d'un avis n'est pas fourni | Avis affichés sans nom | Prénom dans la réponse du Review Service |
| Pas de pagination | Listes chargées en entier puis découpées dans le navigateur | Paramètres `page` et `size` |
| Pas de canal temps réel | Notifications relues toutes les 30 secondes | WebSocket ou SSE |
| Pas de passerelle bancaire | Paiement traité par le backend, sans carte | Intégration d'un prestataire de paiement |

Comportements du backend à connaître :

- **Sécurité du Review Service** : il fait confiance aux en-têtes `X-User-Id` et `X-User-Role`, qu'un appelant peut modifier. Il devrait lire l'identité dans le jeton, comme les autres services.
- Un paiement accepté confirme la réservation, même si le prestataire ne l'a pas encore acceptée.
- Le prix est celui du service, quelle que soit la durée du créneau.
- Un remboursement reste possible après un service terminé.
- Une réservation en attente dont la date est passée ne peut plus être acceptée.
- Deux disponibilités d'un prestataire peuvent se chevaucher.
