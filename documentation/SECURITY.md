# Sécurité (version 0.10)

- **Aucun secret dans le dépôt ni dans l'application** : la clé des versions de test est dans les secrets de GitHub, `google-services.json` est ignoré par git. La clé du Play Store n'existe pas encore.
- **Même Wi-Fi** : les messages ne sont pas chiffrés. Ils contiennent le surnom, la tenue et les coups. Tout ce qui arrive est coupé, nettoyé et vérifié ; une ligne trop longue est raccrochée. Pas de texte libre : seulement huit phrases choisies.
- **Salles en ligne (pas encore ouvertes)** : connexion chiffrée, numéro anonyme par téléphone, règles dans `cloud/rules.json`. Un inconnu ne peut ni lire une salle, ni y écrire, ni prendre une place occupée. Seul l'hôte écrit comme hôte. `CloudTest` essaie chacune de ces tricheries.
- **Limite connue** : l'hôte garde le vrai plateau, donc un hôte qui modifie son application peut tricher dans sa propre partie. Sans gravité entre amis ; à revoir avant tout classement en ligne, qui devra être calculé par un serveur.
- **Limite connue** : rien ne freine encore quelqu'un qui créerait des salles à la chaîne. À prévoir avant l'ouverture : App Check et alerte de dépense.
- **Options de test** (ouvrir un écran, jouer tout seul, faux serveur) : seulement dans la version de développement, absentes de l'APK installé.
