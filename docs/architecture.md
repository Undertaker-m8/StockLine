# Architecture

## Modules du backend

| Module | Rôle |
| --- | --- |
| `catalog` | Produits |
| `location` | Entrepôts et magasins |
| `inventory` | Stock courant et mouvements ; seul module qui modifie le stock |
| `sales` | Ventes et idempotence |
| `transfer` | Transferts et leur machine à états |
| `purchasing` | Fournisseurs et commandes |
| `reporting` | Instantanés quotidiens, rapports et e-mails |
| `security` | Connexion, comptes, droits par rôle et par lieu |
| `common` | Erreurs, pagination, transactions avec relance |
| `demo` | Données d'exemple (profil `demo`) |

Chaque module est découpé en `api` (contrôleurs), `service` (règles métier), `repository` et `domain`. Un module désigne les objets d'un autre par leur identifiant.

## Parcours d'une vente

1. Le contrôleur valide la requête et exige l'en-tête `Idempotency-Key`.
2. `SaleService` vérifie le lieu du vendeur. Si la clé est déjà connue, il renvoie la vente existante.
3. `SaleRecorder` ouvre une transaction, enregistre la vente et appelle `InventoryService.apply`.
4. L'inventaire traite les produits par identifiant croissant, vérifie le stock, le met à jour et ajoute un mouvement par produit.
5. Si une ligne de stock a changé entre-temps, tout est annulé puis relancé, trois fois au maximum.

## Droits sur un transfert

| Action | Qui |
| --- | --- |
| Demander, annuler | Manager de l'origine ou de la destination |
| Approuver, rejeter, expédier | Manager de l'origine, qui détient le stock |
| Recevoir | Manager de la destination |

Un administrateur peut tout faire.

## Rapports

Un travail de nuit enregistre le stock de chaque produit à la fin de la journée. Le lundi à 6 h et le premier du mois à 6 h, l'application compare la période terminée à la précédente, enregistre le résultat en JSON et l'envoie aux administrateurs et aux managers concernés. Un rapport enregistré n'est jamais recalculé.

Pour l'entreprise entière, un jour de rupture est un jour où tous les magasins sont à zéro : le stock de l'entrepôt n'est pas accessible aux clients.
