# Plan : le réseau social de NEXT?!

Demandé par Amine le 23/12/2026. Travail sur la branche `social`, à fusionner quand la version en cours est publiée.

## Ce qu'Amine a demandé
- Un vrai réseau social, un peu comme Twitter : publier du texte, des emojis et des stickers. Photos et vidéos plus tard (serveur payant).
- Voir la page des autres. Photo de profil, qui s'agrandit quand on la touche.
- Bloquer sans effacer les messages (garder une preuve). Effacer les messages est un choix à part.
- Couper les messages OU les invitations d'une personne, séparément.
- Un chat du jeu, à part du réseau social : jouer avec des gens de son pays ou de sa région. Localisation si la personne veut, sinon elle choisit son pays.
- Le réseau social ne doit PAS ressembler au jeu. Design à faire après.

## État
| Morceau | Serveur (règles + code) | Écran |
|---|---|---|
| Bloquer en gardant les messages, débloquer, effacer sa copie, anciennes conversations | écrit | écrit |
| Couper les messages, couper les invitations | écrit | écrit |
| Limites : 3 messages par seconde, 1 invitation toutes les 20 s par ami, 1 publication toutes les 15 s, 1 réponse toutes les 3 s | écrit | - |
| Page : nom, présentation, pays, photo en deux tailles | écrit | à faire |
| Fil du monde, de son pays, de ses amis ; publier, répondre, cœur, effacer, signaler | écrit | à faire |
| Tout effacer en partant | écrit | à relier au bouton |
| Joueurs de son pays, chat du jeu | à faire | à faire |
| Dessin des stickers | - | à faire |

## Ados et adultes
Décidé par Amine : ouvert aux ados. Protections :
- **Deux espaces séparés, imposés par le serveur** : 13-17 ans et 18 ans et plus. On ne voit ni les pages, ni les publications, ni les réponses de l'autre espace. Rien avant 13 ans.
- Un adulte ne peut pas redevenir ado, même en refaisant sa page. Un ado peut devenir adulte ; ses anciennes publications sont alors effacées.
- Photo de profil pour tous, DÉCIDÉ par Amine le 23/12/2026. Celle d'un ado n'est visible que dans l'espace des ados et par ses amis.
- Deux personnes d'âges différents peuvent rester amies par code (famille), car le code se donne en personne.
- Vocal, vidéo et envoi de photos entre inconnus : fermés aux ados (proposé par Claude, pas encore confirmé par Amine ; rien de cela n'existe encore).
- **Limite** : l'âge est déclaré, pas vérifié. Un adulte peut mentir, ou réinstaller le jeu. À traiter avant l'ouverture : signaux d'âge des stores, modération humaine, lois selon les pays (à faire vérifier).

## Contrôle des photos (demandé par Amine le 23/12/2026)
- Une photo reste cachée à tous tant que `scripts/look.py` ne l'a pas acceptée. Les règles du serveur l'imposent : contrôle en panne = aucune nouvelle photo visible. Changer la photo annule l'accord.
- La grande est jugée ; la petite doit être sa copie, sinon c'est refusé.
- Photo refusée : effacée du serveur. La page garde le personnage. On peut signaler une page.
- Détecteur retenu : Marqo/nsfw-image-detection-384 (Apache 2.0, 22 Mo). 98,56 % annoncés par son auteur, sur ses propres images : PAS vérifié par nous.
- **Mesuré le 23/12/2026** sur 1 200 photos normales, réglage 0,3 : 5,2 % refusées par erreur (visages 5,4 %, de 1,5 % à 8,3 % selon l'origine ; bikini 18 % sur 22 photos ; torse nu 3,7 % sur 54). Tableaux de nus : 3 refusés sur 5.
- **Non mesuré** : la part des photos sexuelles qui passent quand même.
- Reste : le faire tourner tout seul (demande la vraie base et sa clé secrète, jamais dans le dépôt public).
- Aucun détecteur ne voit tout : les signalements doivent être lus par quelqu'un.
- Google Play exige des applis sociales : règles publiques de protection des enfants, contact désigné, signalement des images d'abus sur mineurs aux autorités (https://support.google.com/googleplay/android-developer/answer/14747720). À préparer avec un juriste.

## Choix techniques
- **Preuve** : chacun n'efface que SA copie. Un message quitte le serveur quand les deux l'ont effacé. L'autre ne sait pas ce qu'on a décidé sur lui.
- **Photo de profil** : pas besoin de serveur payant. Réduite sur le téléphone (environ 4 Ko à côté des messages, 30 Ko au plus en grand).
- **Pays** : proposé d'après le réseau du téléphone, sans GPS ni autorisation ; la personne peut le changer. Région : choisie dans une liste, facultative.

## À décider ou à faire avant l'ouverture au public
1. Âge : DÉCIDÉ par Amine le 23/12/2026, « ados aussi ». Voir « Ados et adultes ».
2. Qui lit les signalements, et en combien de temps.
3. Photos de profil : voir « Contrôle des photos ».
4. Base de données : Europe ou États-Unis (définitif).
5. Mettre à jour PRIVACY, DATA-SAFETY et SECURITY.
6. COSTS : mesurer le fil sur la vraie base (10 Go gratuits par mois, 100 personnes connectées en même temps).

## Âge selon le pays (articles de presse et résumés lus le 23/12/2026, pas les lois elles-mêmes ; à faire vérifier par un juriste)
| Pays | Situation |
|---|---|
| Australie | Interdit aux moins de 16 ans depuis le 10/12/2025 |
| Indonésie | Moins de 16 ans, depuis le 28/03/2026, plateformes « à haut risque » |
| Malaisie | Moins de 16 ans, depuis juin 2026 (sources pas d'accord sur la date) |
| Grèce | Moins de 15 ans, à partir du 01/01/2027 |
| France | 1re loi censurée en août 2026. Nouveau projet : moins de 15 ans, visé au 01/04/2027 pour les nouveaux comptes, pas encore voté (https://www.touteleurope.eu/societe/interdiction-des-reseaux-sociaux-aux-moins-de-15-ans-le-gouvernement-francais-souhaite-que-son-projet-de-loi-s-applique-des-le-1er-avril-2027/) |
| Royaume-Uni | Moins de 16 ans, annoncé pour mars 2027 |
| Maroc, Algérie, Tunisie, autres | Pas cherché |

Conséquence : l'âge minimum du réseau social doit être un réglage PAR PAYS, modifiable sans refaire l'application. Le jeu seul n'est pas dans ce cas (à confirmer).
Outils des stores pour connaître la tranche d'âge : Apple Declared Age Range, Google Play Age Signals (encore en bêta en novembre 2026 selon un guide).
