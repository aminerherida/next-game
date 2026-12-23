# Google Play « Sécurité des données » : réponses pour la version 0.10

À refaire dès qu'on ajoute la pub (AdMob), les comptes ou le jeu en ligne.

| Question | Réponse aujourd'hui | Pourquoi (vérifié dans le code) |
|---|---|---|
| L'appli collecte ou partage des données ? | Non | Aucun serveur, aucun SDK de pub ou de mesure dans `app/build.gradle.kts` |
| Compte obligatoire ? | Non | Pas de compte |
| Données chiffrées en transit ? | À vérifier à la date d'envoi | La partie Wi-Fi envoie surnom, tenue, coups et messages écrits d'un téléphone à l'autre, sans chiffrement, et rien ne passe par nous |
| Suppression des données ? | Oui, dans le jeu | Paramètres > Effacer ma progression |
| Pub ? | Non | À changer avec AdMob |

Point à trancher avant l'envoi : relire la définition officielle de « collecte » de Google pour le jeu en Wi-Fi local.
