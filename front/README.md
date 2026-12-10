# Flick-Flicks · Application Android

Application Kotlin et Jetpack Compose. Elle reprend la maquette Figma « Flick-flicks » (écran de 393 × 852) et appelle le backend Firebase décrit dans [back/README.md](../back/README.md).

## Lancer l'application

1. Démarre le backend dans un terminal : `cd back && npm start`, puis attends **All emulators ready!**
2. Facultatif : `npm run demo` crée Alice et Sam (amis), avec le mot de passe `Cinema123!`.
3. Ouvre `front/` dans Android Studio, ou lance `./gradlew installDebug` avec un émulateur Android démarré (API 26 ou plus).
4. Connecte-toi avec `alice@flick.test` / `Cinema123!`, ou crée un compte depuis **Sign up**.

L'émulateur Android joint l'ordinateur à l'adresse `10.0.2.2` (Auth 9099, Firestore 8181, Functions 5001).

Si l'application contient une configuration `google-services.json` (plugin Google Services), Firebase crée l'application par défaut au démarrage. L'app utilise alors le vrai projet, et les notifications push deviennent disponibles. Sans cette configuration, elle parle aux émulateurs locaux.

## Tests

```sh
./gradlew assembleDebug                 # compile l'APK debug
./gradlew connectedDebugAndroidTest     # parcours complet, avec les émulateurs Firebase démarrés
```

Le test `MovieNightTest` crée un compte par l'interface, choisit le pseudo, devient ami avec un second compte et crée une soirée en l'invitant. Le second compte accepte, puis les deux comptes aiment le même film, et le test vérifie l'écran du match.

## Écrans

| Écran | Maquette Figma | Fonctions du backend |
|---|---|---|
| Accueil | welcome page | |
| Connexion | sign in | Firebase Auth, réinitialisation du mot de passe |
| Inscription | sign up | Firebase Auth + `createProfile` |
| Choix du pseudo (compte sans pseudo) | style de sign up | `createProfile` |
| Lobby : créer, rejoindre, mes soirées | Landing | `groups` en temps réel, compteur d'invitations |
| Créer un groupe | Group Creation, composant category | `createGroup`, `getCatalogOptions`, `updateGroupFilters`, `inviteFriend` |
| Amis : recherche, suivre, suivre en retour | style de Group Creation | `searchUser`, `setFollow`, `connections` |
| Invitation reçue | Join Group / Lobby | `invitations`, `respondToInvitation` |
| Salle d'attente | style de Landing | `renameGroup`, `deleteGroup`, `inviteFriend`, `updateGroupFilters`, `startSession` |
| Vote par swipe | Swipe | `submitSwipe`, votes du tour en cours |
| En attente des autres | style de Swipe | `groups/{id}` (totalVotes) |
| Match et où regarder | choose movie | `getMatchAvailability` (attribution affichée) |
| Pas de match, 2e tour | style de Swipe | `startNextRound` |
| Réglages | Settings / Profile | notifications (`setPushDevice`), déconnexion, suppression du compte |

Les couleurs, les polices (Bebas Neue, Brawler, Inter, sous licence OFL et incluses dans `res/font`), les rayons et les dimensions viennent de la maquette : voir [Theme.kt](app/src/main/java/app/flickflicks/ui/theme/Theme.kt). Le logo et les icônes des réglages sont exportés de Figma.

## Écarts avec la maquette

- **Connexion par email :** la maquette affiche « Username » sur l'écran de connexion, mais Firebase Auth se connecte avec l'email, et le backend n'offre pas de recherche email par pseudo. Le champ s'appelle donc « Email ». Le pseudo se choisit à l'inscription.
- **Écrans ajoutés :** la maquette ne contient pas la salle d'attente, les amis, l'attente des votes, le résultat sans match ni le choix du pseudo. Ces écrans reprennent ses composants (page crème, champs, puces d'amis, cartes, boutons).
- **Boutons de vote :** une croix et un cœur ont été ajoutés dans les deux ronds pour indiquer leur sens. Un appui sur l'affiche montre le résumé du film.
- **Réglages :** « Edit your profile » affiche l'email, car le pseudo ne peut pas être modifié côté backend. « Account settings » ouvre la page amis. « Contact us » ouvre les issues GitHub du projet.

## Organisation du code

```
app/src/main/java/app/flickflicks/
├── MainActivity.kt            entrée, ouverture d'une invitation depuis une notification
├── data/                      FlickRepository (Auth, Firestore, Functions), modèles, messages d'erreur
├── push/                      Firebase Cloud Messaging (jeton, canal, notification)
└── ui/
    ├── AppViewModel.kt        session, navigation, données temps réel, actions
    ├── FlickApp.kt            choix de l'écran
    ├── components/            boutons, champs, menu déroulant, puces, cartes
    ├── screens/               écrans regroupés par parcours
    └── theme/                 couleurs, polices, styles de texte
```
