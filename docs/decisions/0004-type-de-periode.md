# 4. Type de période des rapports

## Contexte

`weekly_report` contient aussi les rapports mensuels et n'acceptait qu'un rapport par début de période et par lieu. Un mois qui commence un lundi entrait en conflit avec la semaine du même jour.

## Décision

La migration V2 ajoute `period_type` (`WEEK` ou `MONTH`) et l'inclut dans la contrainte d'unicité.
