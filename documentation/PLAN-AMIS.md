# Plan : amis, messages privés, chat vocal

| Morceau | État | Ce qu'il faut |
|---|---|---|
| Chat écrit pendant une partie | Écrit (0.10), en test | Rien de plus |
| Jeu à distance | Écrit, testé sur un faux serveur, fermé | Base de données (région à choisir, définitive) et connexion anonyme |
| Comptes et profils | Numéro anonyme par téléphone : écrit et testé | Connexion Google plus tard, pour retrouver ses amis sur un autre téléphone |
| Liste d'amis (code, demande, accord, retrait) | Écrit, règles testées sur un faux serveur, fermé | Base de données |
| Messages privés, même hors partie, invitation à jouer, blocage, signalement | Écrit, règles testées sur un faux serveur, fermé | Base de données. Pour être prévenu quand le jeu est fermé : notifications, qui demandent un petit serveur (Cloud Functions, carte bancaire) |
| Chat vocal | À faire | Comptes, jeu à distance, serveur relais |

## Messages privés
- Seulement entre amis acceptés des deux côtés : un inconnu ne peut jamais écrire.
- Chaque conversation n'est lisible que par ses deux membres (règles du serveur, testées comme celles des salles).
- Texte seulement au début : pas de photo, pas de lien cliquable.
- Bloquer et signaler depuis chaque message. Les règles de Google sur les contenus écrits par les joueurs demandent les deux, avec des règles de conduite à accepter et quelqu'un qui lit les signalements.
- Suppression du compte et des messages depuis le jeu.

## Chat vocal
- Entre les deux joueurs d'une même partie seulement, micro coupé au départ, bouton bien visible pour l'ouvrir.
- Le son passe directement d'un téléphone à l'autre (WebRTC), rien n'est enregistré.
- Quand deux réseaux refusent de se parler directement, il faut un serveur relais. C'est le seul morceau qui peut coûter de l'argent : prix à lire avant de choisir.
- À essayer sur deux vrais téléphones : un téléphone virtuel ne dit rien de la qualité du son.

## À décider avec le propriétaire
1. Région de la base (définitive).
2. Âge minimum pour écrire et parler.
3. Qui lit les signalements.

## Ordre
Ouvrir la base (jeu à distance, amis et messages d'un coup), essayer sur deux vrais téléphones, puis notifications, puis vocal.
