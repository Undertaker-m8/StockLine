# 3. Écart à la réception d'un transfert

## Contexte

Dix articles sont expédiés, huit arrivent. Le cahier des charges demande que la destination augmente de la quantité reçue et que l'écart devienne une perte. Avec une entrée de 8 et une perte de 2, la somme des mouvements donnerait 6 alors que le stock réel est de 8.

## Décision

La destination enregistre `TRANSFER_IN` de 10, la quantité expédiée, puis `LOSS` de 2 avec une note. Le stock augmente bien de 8.

## Conséquences

- La somme des mouvements reste égale au stock.
- La perte est visible dans l'historique de la destination, avec le numéro du transfert.
