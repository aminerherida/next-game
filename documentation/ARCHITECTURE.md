# Comment le jeu est construit (version 0.10)

| Dossier | Rôle |
|---|---|
| `puzzle-engine` | Les règles, sans aucune image : types d'énigmes, solveur, niveaux à deux, parties à deux téléphones. Le même code tourne en Java et en JavaScript, et les deux doivent donner le même résultat. |
| `content` | Fabrique et vérifie les listes de niveaux. |
| `app` | L'application Android (Kotlin, Jetpack Compose) : écrans, personnages, sons, sauvegarde. |
| `scripts` | Contrôles des niveaux et des textes, visites automatiques sur téléphone virtuel. |
| `cloud` | Règles des salles en ligne (Firebase Realtime Database). Pas encore branché. |

## Une partie à deux téléphones
- Celui qui invite est toujours `?` (Huh). Son téléphone garde le seul vrai plateau (`Room`).
- Celui qui rejoint est toujours `!` (Aha). Il voit ses pas tout de suite (`Guess`), mais le plateau de l'hôte a toujours raison.
- Un coup sur le personnage de l'autre est refusé deux fois : sur le téléphone qui joue, puis par le vrai plateau.
- Les messages passent par une ligne (`Wire`) : prise directe sur le même Wi-Fi (`Link.kt`) ou salle en ligne (`Cloud.kt`). Les règles du jeu ne changent pas.
- Ligne coupée : chaque côté le remarque au silence, l'invité rappelle tout seul et retrouve le même plateau.

## Codes
4 ou 8 lettres : l'adresse du téléphone sur le Wi-Fi. 6 lettres : une salle en ligne, tirée au hasard.

## Sauvegarde
Tout est sur le téléphone (DataStore). Une victoire en solo déjà gagnée peut améliorer les étoiles, jamais redonner des points.

## Tests automatiques (GitHub Actions)
`try` : contrôles rapides et compilation. `two` : deux téléphones virtuels jouent ensemble. `build` : tout, puis l'APK n'est publié que si chaque partie a réussi.
