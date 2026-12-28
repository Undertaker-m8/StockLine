# 2. Verrouillage optimiste du stock

## Contexte

Deux ventes simultanées du dernier article ne doivent pas réussir toutes les deux.

## Décision

`stock_level` porte une colonne `version`. Si deux transactions modifient la même ligne, la seconde échoue et recommence dans une nouvelle transaction, trois fois au maximum. Elle relit alors le stock à jour. La contrainte `CHECK (quantity >= 0)` reste le dernier filet de sécurité.

Les conflits sont rares, car deux vendeurs vendent rarement le même produit du même lieu à la même seconde. Un verrou pris à chaque lecture ralentirait tout le monde pour un cas exceptionnel.

La relance utilise `@Retryable` de Spring Framework 7, qui remplace la bibliothèque Spring Retry.

Les transferts et les commandes sont verrouillés pendant leur changement d'état (`SELECT ... FOR UPDATE`) : une même livraison ne peut pas être enregistrée deux fois.

## Conséquences

- Sous une très forte contention sur un seul produit, une vente peut épuiser ses relances. L'API répond alors 409 et la vente peut être renvoyée avec la même clé.
