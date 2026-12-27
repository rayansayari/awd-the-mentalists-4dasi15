# ServiceHub, frontend Angular

Application web de la plateforme de réservation de services : espaces client, prestataire et administrateur. Elle parle uniquement à l'API Gateway, sur `http://localhost:9090`.

## Démarrer

Il faut Node.js 22.12 (ou 24 et plus récent) et Docker.

1. Démarrer le backend :

   ```bash
   cd backend
   docker compose up -d --build
   ```

2. Démarrer le frontend :

   ```bash
   cd frontand
   npm install
   npm start
   ```

3. Ouvrir <http://localhost:4200>.

Si la page affiche « Impossible de joindre le serveur », l'API Gateway n'est pas démarrée.

Après le démarrage du backend, compter environ deux minutes avant que tous les services répondent. Avant cela, les pages affichent « Un service est momentanément indisponible ».

Si Docker signale que le port 8082 est déjà pris, ajouter `CATALOGUE_HOST_PORT=8092` dans `backend/.env`.

## Comptes

- **Client et prestataire** : page « Créer un compte ».
- **Administrateur** : le backend refuse de créer un administrateur par l'inscription. Le premier rôle `ADMIN` se donne en base ; ensuite, un administrateur peut changer le rôle des autres dans « Utilisateurs ».

## Commandes

| Commande | Effet |
|---|---|
| `npm start` | Serveur de développement sur le port 4200 |
| `npm run build` | Version de production dans `dist/` |
| `npm test -- --watch=false` | Tests unitaires, une seule fois |

## Changer l'adresse de la Gateway

Modifier `gatewayUrl` dans `src/environments/environment.ts` (production) et `src/environments/environment.development.ts` (développement). Aucune autre adresse n'est écrite dans l'application.

La suite est dans [FRONTEND_DOCUMENTATION.md](FRONTEND_DOCUMENTATION.md) : architecture, routes, appels à l'API et limites du backend.
