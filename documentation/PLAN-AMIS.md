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

## Réseau social dans NEXT?! (demande d'Amine, 23/12/2026)
**Demandé par Amine**
- NEXT?! devient aussi un lieu pour se rencontrer et combattre la solitude : un seul compte, une seule liste d'amis, pour jouer ET pour s'écrire.
- Pouvoir couper les messages d'une personne, OU couper ses invitations à jouer : deux réglages séparés.
- Appel, vidéo et photos : débloqués seulement après un minimum d'échanges.

**Proposé, pas encore validé par Amine**
- Rencontrer un inconnu en jouant : partie à deux avec quelqu'un de sa langue, sans chat libre. Le chat s'ouvre si les DEUX disent oui.
- Trois réglages par ami : couper les messages, couper les invitations, bloquer (existe déjà : coupe tout et efface la conversation). L'autre n'est pas prévenu.
- Une seule invitation en attente par personne, et une pause après plusieurs refus.
- Déblocage (vocal, puis vidéo, puis photos) : messages écrits par les deux, parties jouées ensemble, et accord des deux.
- 18 ans et plus pour rencontrer des inconnus ; le jeu et les amis par code gardent leur propre âge.

**Ce que ça change**
- Règle actuelle « un inconnu ne peut jamais écrire » : reste vraie, sauf accord des deux après une partie.
- Pas de chat aléatoire : règle 1.2 d'Apple (« random or anonymous chat », lue le 22/12/2026). Google Play exige le blocage pour les messages privés, le signalement et une vraie modération.
- À faire avant l'ouverture : limite de vitesse des messages côté serveur, choix de la personne qui lit les signalements, mise à jour de PRIVACY et DATA-SAFETY.
