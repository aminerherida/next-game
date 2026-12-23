# Sécurité (version 0.10)

- **Aucun secret dans le dépôt ni dans l'application** : la clé des versions de test est dans les secrets de GitHub, `google-services.json` est ignoré par git. La clé du Play Store n'existe pas encore.
- **Même Wi-Fi** : les messages ne sont pas chiffrés. Ils contiennent le surnom, la tenue, les coups et les messages écrits. Tout ce qui arrive est coupé, nettoyé et vérifié ; une ligne trop longue est raccrochée.
- **Messages écrits** : seulement pendant une partie, avec la personne à qui on a donné son code. 140 signes, signes invisibles retirés, six messages par dix secondes au plus, jamais enregistrés. Un bouton les coupe ; l'ami est prévenu. Avant d'ouvrir les salles en ligne au public : signalement, blocage, âge et règles de conduite (voir `PLAN-AMIS.md`).
- **Salles en ligne (pas encore ouvertes)** : connexion chiffrée, numéro anonyme par téléphone, règles dans `cloud/rules.json`. Un inconnu ne peut ni lire une salle, ni y écrire, ni prendre une place occupée. Seul l'hôte écrit comme hôte. `CloudTest` essaie chacune de ces tricheries.
- **Limite connue** : l'hôte garde le vrai plateau, donc un hôte qui modifie son application peut tricher dans sa propre partie. Sans gravité entre amis ; à revoir avant tout classement en ligne, qui devra être calculé par un serveur.
- **Limite connue** : rien ne freine encore quelqu'un qui créerait des salles à la chaîne. À prévoir avant l'ouverture : App Check et alerte de dépense.
- **Options de test** (ouvrir un écran, jouer tout seul, faux serveur) : seulement dans la version de développement, absentes de l'APK installé.
