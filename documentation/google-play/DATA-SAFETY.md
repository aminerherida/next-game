# Google Play « Sécurité des données » : réponses pour la version 0.11

À refaire dès qu'on ajoute la pub (AdMob) ou des comptes avec un nom.

| Question | Réponse aujourd'hui | Pourquoi (vérifié dans le code) |
|---|---|---|
| L'appli collecte ou partage des données ? | Oui, si on joue à distance ou si on ajoute des amis | Numéro anonyme, surnom, tenue, coups, messages, liste d'amis, signalements, dans la base en Belgique (Firebase). Aucun SDK de pub ou de mesure |
| Compte obligatoire ? | Non | Numéro anonyme donné par Firebase, rien à remplir |
| Données chiffrées en transit ? | À vérifier à la date d'envoi | La partie Wi-Fi envoie surnom, tenue, coups et messages écrits d'un téléphone à l'autre, sans chiffrement. À distance, tout passe en HTTPS |
| Suppression des données ? | Oui, dans le jeu | Paramètres > Effacer ma progression, et Mes amis > Effacer tout ce qui est en ligne |
| Pub ? | Non | À changer avec AdMob |

Point à trancher avant l'envoi : relire la définition officielle de « collecte » de Google pour le jeu en Wi-Fi local.
