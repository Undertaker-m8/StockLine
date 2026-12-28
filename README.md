# StockLine

Gestion de stocks pour une entreprise qui possède un entrepôt et plusieurs magasins de bricolage et de pièces industrielles.

Deux vendeurs vendent le dernier article en même temps, un transfert se perd en route, et plus personne ne sait pourquoi le stock affiché est faux. StockLine enregistre chaque variation de stock, la vérifie et permet de la retracer.

![Rapport hebdomadaire](docs/images/rapport.png)

## Fonctionnalités

- Ventes de plusieurs articles, refusées en entier si le stock manque, sans doublon en cas de double envoi
- Recherche d'une pièce manquante dans les autres lieux, puis demande de transfert
- Transferts suivis étape par étape, avec les écarts de réception enregistrés comme pertes
- Commandes fournisseurs, reçues en une ou plusieurs fois
- Historique des mouvements, impossible à modifier
- Corrections d'inventaire avec motif obligatoire
- Alertes de stock bas
- Rapports par semaine et par mois, qui distinguent une baisse des ventes d'une rupture de stock
- Trois rôles (administrateur, manager, vendeur), chacun limité à son lieu par le serveur

## Lancer le projet

Il faut Docker.

```bash
cp .env.example .env
# renseigner JWT_SECRET dans .env, par exemple avec : openssl rand -hex 32
docker compose up -d --build
```

| Service | Adresse |
| --- | --- |
| Application | http://localhost:8081 |
| E-mails envoyés (Mailpit) | http://localhost:8025 |

Comptes de démonstration, mot de passe `demo1234` :

| Compte | Rôle | Lieu |
| --- | --- | --- |
| admin@stockline.demo | Administrateur | Tous |
| plateforme@stockline.demo | Manager | Plateforme de Vénissieux |
| manager@stockline.demo | Manager | Magasin de Lyon |
| manager.grenoble@stockline.demo | Manager | Magasin de Grenoble |
| vendeur@stockline.demo | Vendeur | Magasin de Lyon |

## Développement

Prérequis : JDK 21, Node 24, Docker.

```bash
docker compose up -d db mailpit
cd backend && ./mvnw spring-boot:run     # http://localhost:8080
cd frontend && npm install && npm start  # http://localhost:4200
```

La documentation de l'API est sur http://localhost:8080/swagger-ui.html.

```bash
cd backend && ./mvnw verify      # tests unitaires et d'intégration
cd frontend && npm test
```

## Preuve de concurrence

`SaleConcurrencyTest` lance 20 vendeurs au même instant sur le dernier exemplaire d'un produit, dans une vraie base PostgreSQL, cinq fois de suite :

| Résultat | Attendu et obtenu |
| --- | --- |
| Ventes enregistrées | 1 |
| Refus « stock insuffisant » | 19 |
| Stock final | 0 |

Un second test envoie 20 fois le même formulaire en même temps : une seule vente est créée.

## Architecture

```mermaid
flowchart LR
  UI[Angular] -->|API REST, JWT| API[Contrôleurs]
  API --> S[Ventes, transferts, commandes]
  S --> I[Inventaire]
  I --> DB[(PostgreSQL)]
  R[Rapports planifiés] --> DB
  R --> M[E-mail]
```

Toute modification du stock passe par le module `inventory`. Le détail est dans [docs/architecture.md](docs/architecture.md) et les choix sont expliqués dans [docs/decisions](docs/decisions).

## Technologies

Java 21, Spring Boot 4, PostgreSQL 17, Flyway, Angular 22, Angular Material, Chart.js, Testcontainers, Docker, GitHub Actions.
