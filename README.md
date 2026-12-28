# RE’SERV — Plateforme de réservation de prestations de services

Projet AWD (ESPRIT) — équipe **The Mentalists**.

RE’SERV met en relation des **clients** et des **prestataires professionnels** : consultation des prestations, réservation en ligne, paiement, remboursement, avis et notifications. Le projet repose sur une **architecture microservices** (Spring Boot, API Gateway, Eureka, RabbitMQ, MySQL, Docker) avec un frontend Angular.

**Pour lancer le projet : [Démarrer le projet](#démarrer-le-projet). Pour l'essayer : [Tester l'application](#tester-lapplication).**

## Équipe et microservices

| Membre | Microservice |
|---|---|
| Aymen Fkir | User Service |
| Khadija Bessais | Service Catalogue |
| Rayen Sayari | Provider Service |
| Emna Jbari | Booking Service |
| Youssef Gomri | Payment Service |
| Fares Ben Kheder | Review Service |
| Toute l'équipe | Notification Service (microservice commun) |

## Architecture

<p align="center"><img src="docs/diagrammes/arch.png" alt="Architecture globale" width="100%"></p>

| Composant | Port |
|---|---|
| Frontend Angular (ServiceHub) | 4200 |
| API Gateway | 9090 |
| User Service | 8081 |
| Service Catalogue | 8082 |
| Provider Service | 8083 |
| Booking Service | 8084 |
| Payment Service | 8085 |
| Review Service | 8086 |
| Notification Service (commun) | 8087 |
| Eureka Server | 8761 |

## Démarrer le projet

Toutes les commandes se lancent depuis la racine du dépôt. Elles fonctionnent dans PowerShell comme dans un terminal Linux ou macOS.

### 1. Installer les prérequis

| Outil | Version | À quoi il sert |
|---|---|---|
| [Git](https://git-scm.com/downloads) | récente | Récupérer le code |
| [Docker Desktop](https://www.docker.com/products/docker-desktop/) | récente | Lancer le backend, MySQL et RabbitMQ |
| [Node.js](https://nodejs.org/) | 22.12 (LTS), ou 24 et plus | Lancer le frontend |

Java et Maven ne sont pas nécessaires : Docker compile les services. Prévoir environ 5 Go de mémoire libre pour Docker et 15 Go sur le disque.

### 2. Récupérer le code

```bash
git clone https://github.com/rayansayari/awd-the-mentalists-4dasi15.git
cd awd-the-mentalists-4dasi15
git switch fix-backend-and-add-front
```

### 3. Créer le fichier de configuration

Le fichier `backend/.env` contient les mots de passe locaux. Il n'est pas dans Git : il faut le créer à partir du modèle.

```bash
cp backend/.env.example backend/.env
```

Les valeurs du modèle suffisent pour un essai sur votre ordinateur.

### 4. Lancer le backend

Ouvrir Docker Desktop, attendre qu'il soit prêt, puis :

```bash
docker compose -f backend/docker-compose.yml up -d --build
```

La première fois, compter 5 à 20 minutes selon la connexion : Docker télécharge et compile tout. Ensuite, le démarrage prend environ 2 minutes.

Vérifier que tout fonctionne :

1. La commande suivante doit montrer 11 conteneurs à l'état `Up` :

   ```bash
   docker compose -f backend/docker-compose.yml ps
   ```

2. <http://localhost:8761> (Eureka) doit lister 8 applications : la Gateway et les 7 microservices.
3. <http://localhost:9090/api/services> doit répondre `[]`, une liste vide, au premier lancement. Une erreur 503 signifie que les services démarrent encore : attendre une minute.

### 5. Lancer le frontend

Dans un second terminal :

```bash
cd frontand
npm install
npm start
```

Ouvrir <http://localhost:4200>.

### 6. Créer le premier administrateur

Pour des raisons de sécurité, personne ne peut s'inscrire comme administrateur. Il faut donc :

1. Créer un compte client normal sur <http://localhost:4200/inscription>, par exemple avec l'e-mail `admin@demo.tn`.
2. Lui donner le rôle administrateur. Remplacer `rootpass` si vous avez changé `DB_ROOT_PASSWORD` :

   ```bash
   docker exec user-service-mysql mysql -uroot -prootpass reservation -e "UPDATE users SET role='ADMIN' WHERE email='admin@demo.tn'"
   ```

3. Se déconnecter, puis se reconnecter : l'espace administrateur s'ouvre.

Les administrateurs suivants se nomment depuis la page « Utilisateurs ».

### Arrêter

`Ctrl+C` arrête le frontend. Pour le backend :

```bash
docker compose -f backend/docker-compose.yml down
```

Les données sont conservées. Pour repartir de zéro, ajouter `-v` : **toutes les données locales sont alors effacées définitivement**.

## Tester l'application

La base est vide au départ. Ce scénario la remplit et passe par tous les microservices. Le plus simple est d'utiliser trois fenêtres de navigation privée de navigateurs différents, ou de se déconnecter entre chaque rôle.

| Étape | Rôle | Action | Résultat attendu |
|---|---|---|---|
| 1 | Admin | « Catégories » : ajouter `Plomberie` | La catégorie apparaît dans la liste |
| 2 | Admin | « Services » : ajouter `Réparation de fuite`, 80 DT, 60 minutes | Le service est visible dans le catalogue public |
| 3 | Prestataire | Créer un compte prestataire, puis ouvrir « Ma fiche » et « Créer ma fiche » | La fiche est créée, mais pas encore visible |
| 4 | Prestataire | Ajouter la compétence `Réparation de fuite`, une zone et des horaires, puis « Activer ma fiche » | La fiche devient visible pour les clients |
| 5 | Client | Créer un compte client, ouvrir le service et « Réserver ce service » | Réservation « En attente » |
| 6 | Client | Payer la réservation | « Paiement accepté », puis réservation « Confirmée » grâce à RabbitMQ |
| 7 | Prestataire | Ouvrir la réservation et « Marquer comme terminée » | Réservation « Terminée », le client reçoit une notification |
| 8 | Client | « Mes avis » : donner une note | L'avis apparaît sur la fiche du prestataire |
| 9 | Admin | « Paiements » : ouvrir le paiement et rembourser 30 DT | Le remboursement apparaît dans le détail |

Cas d'erreur à essayer :

| Essai | Résultat attendu |
|---|---|
| Réserver deux fois le même créneau | Refus : le créneau est déjà pris |
| Payer un service à plus de 10 000 DT | Paiement refusé, réservation annulée |
| Annuler une réservation payée | Remboursement automatique |
| Ouvrir `/admin` avec un compte client | Page « Accès refusé » |

Le paiement est simulé par le backend : aucune carte n'est demandée et aucun argent ne circule.

## Lancer les tests automatiques

### Frontend

```bash
cd frontand
npm test -- --watch=false
npm run build
```

### Backend

Avec Java 17 et Maven installés, dans le dossier d'un service :

```bash
cd backend/booking-service
mvn test
```

Sans Java ni Maven, avec Docker, depuis la racine du dépôt :

```bash
docker run --rm -v "${PWD}/backend/booking-service:/app" -w /app maven:3.9-eclipse-temurin-17 mvn -B test
```

Remplacer `booking-service` par `api-gateway`, `catalogue-service`, `payment-service`, `provider-service`, `review-service`, `user-service/user` ou `notification-service/notification`. Ces tests n'ont pas besoin que le projet soit lancé.

### API avec Postman

1. Lancer le backend et créer un administrateur (étapes 4 et 6).
2. Importer `backend/Postman/AWD-All-Microservices.postman_collection.json` dans Postman.
3. Dans les variables de la collection, renseigner `adminEmail` et `adminPassword`. Si vous avez activé `CATALOGUE_HOST_PORT`, mettre aussi `catalogueUrl` à `http://localhost:8092`.
4. Lancer la collection entière avec « Run collection », dans l'ordre des dossiers.

La même chose en ligne de commande :

```bash
npx newman run backend/Postman/AWD-All-Microservices.postman_collection.json --env-var adminEmail=admin@demo.tn --env-var adminPassword=VOTRE_MOT_DE_PASSE
```

### Automatiquement, avec GitHub Actions (CI/CD)

À chaque `push` et à chaque Pull Request vers `main`, GitHub lance le fichier [`.github/workflows/ci.yml`](.github/workflows/ci.yml) :

1. les tests des 7 microservices, de la Gateway et d'Eureka, en parallèle ;
2. les tests et la construction du frontend Angular ;
3. si tout a réussi, la construction des 9 images Docker.

Le résultat est visible dans l'onglet **Actions** du dépôt et en bas de chaque Pull Request. Quand les tests d'un service Maven échouent, leurs rapports sont téléchargeables pendant 7 jours sur la page de l'exécution. Aucun vrai mot de passe n'est utilisé : la configuration vient de `backend/.env.example`. Le projet n'est pas déployé automatiquement.

## Adresses utiles

| Adresse | Contenu |
|---|---|
| <http://localhost:4200> | Application |
| <http://localhost:9090> | API Gateway, seule adresse utilisée par le frontend |
| <http://localhost:8761> | Eureka : services enregistrés |
| <http://localhost:15672> | RabbitMQ : files et messages (`guest` / `guest`) |
| <http://localhost:8085/swagger-ui.html> | Documentation du Payment Service |
| `localhost:3307` | MySQL (`root`, mot de passe `DB_ROOT_PASSWORD`) |

## En cas de problème

| Message | Solution |
|---|---|
| `env file … .env not found` | Refaire l'étape 3 |
| `bind: … port 8082` déjà utilisé | Dans `backend/.env`, enlever le `#` devant `CATALOGUE_HOST_PORT=8092`, puis relancer l'étape 4 |
| Un autre port est déjà utilisé | Arrêter le programme qui l'occupe (souvent un MySQL, un RabbitMQ ou un service lancé dans l'IDE) |
| `Cannot connect to the Docker daemon` | Ouvrir Docker Desktop et attendre qu'il soit prêt |
| « Impossible de joindre le serveur » dans l'application | Le backend n'est pas lancé : étape 4 |
| « Un service est momentanément indisponible » | Un service démarre encore : attendre une à deux minutes |
| `Access denied for user` dans les journaux | Le mot de passe a changé après le premier lancement. Remettre l'ancien, ou repartir de zéro avec `down -v` (efface les données) |
| « Trop de demandes en peu de temps » | Limite de 100 requêtes par minute du User Service : patienter une minute |

Lire les journaux d'un service :

```bash
docker compose -f backend/docker-compose.yml logs --tail 100 booking-service
```

## Structure du dépôt

```text
awd-the-mentalists-4dasi15/
├── backend/
│   ├── discovery-server/
│   ├── api-gateway/
│   ├── user-service/
│   ├── catalogue-service/
│   ├── provider-service/
│   ├── booking-service/
│   ├── payment-service/
│   ├── review-service/
│   ├── notification-service/
│   ├── Postman/          # Tests de l'API
│   ├── .env.example      # Modèle de configuration
│   └── docker-compose.yml
├── frontand/             # Application Angular
├── docs/
│   ├── rapport/          # Document technique (Markdown et Word)
│   ├── presentation/     # Présentation de la séance 4
│   └── diagrammes/       # Diagrammes (images et sources Mermaid)
└── README.md
```

## Documentation

- [Frontend : architecture, routes, appels à l'API et limites du backend](frontand/FRONTEND_DOCUMENTATION.md)
- [Document technique complet](docs/rapport/Rapport_Technique.md) (version Word : `docs/rapport/Rapport_Technique_RESERV.docx`)
- Présentation de la séance 4 : `docs/presentation/`
- Diagrammes : [`docs/diagrammes/`](docs/diagrammes/)

## Stack technique

Java 17 · Spring Boot · Spring Cloud Gateway · Eureka · Spring Security (JWT) · REST · RabbitMQ · MySQL · Docker / Docker Compose · Angular 21 · Git / GitHub · Postman.

## Gestion de projet

GitHub Projects (tableau Kanban : À faire, En cours, En revue, Terminé), branches Git et Pull Requests, itérations d'une semaine.
