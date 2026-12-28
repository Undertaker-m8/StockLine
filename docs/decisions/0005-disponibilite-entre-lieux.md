# 5. Disponibilité d'une pièce dans les autres lieux

## Contexte

Quand une pièce manque dans un magasin, le manager doit savoir quel autre lieu peut l'envoyer. Or chaque utilisateur est limité au stock de son propre lieu.

## Décision

`GET /api/stock/availability` donne aux managers et aux administrateurs les quantités disponibles dans tous les lieux, pour des produits précis. L'accès est en lecture seule. Un vendeur reste limité à son lieu et reçoit une erreur 403.

La pièce est ensuite demandée par un transfert, que le lieu d'origine approuve et expédie.
