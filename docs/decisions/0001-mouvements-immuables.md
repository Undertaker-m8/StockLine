# 1. Les mouvements de stock sont immuables

## Contexte

Quand un stock est faux, il faut pouvoir dire quand et pourquoi il l'est devenu.

## Décision

Chaque variation crée une ligne dans `stock_movement`, dans la même transaction que la mise à jour de `stock_level`. Une erreur se corrige par un mouvement inverse. Un trigger PostgreSQL refuse toute modification ou suppression.

## Conséquences

- La somme des mouvements est toujours égale au stock courant, ce que les tests vérifient.
- Le stock de n'importe quel jour peut être reconstruit. Les instantanés quotidiens s'appuient dessus et peuvent être rattrapés après une panne.
- La table grossit en continu ; elle est indexée par produit, lieu et date.
