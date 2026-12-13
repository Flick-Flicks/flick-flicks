# Flick-Flicks pour Android

L’application utilise Kotlin, Jetpack Compose et Firebase. La variante `debug` utilise les émulateurs Firebase locaux. La release utilise la configuration du projet Firebase déployé.

## Lancer la démo

1. Dans le dossier `back/`, suis le [guide de démarrage](../README.md). Sur une installation neuve, lance `npm ci` puis `npm run setup`. Démarre ensuite `npm start`. Si la console Firebase est déjà ouverte sur [le port 4000](http://127.0.0.1:4000), réutilise le serveur existant. Dans un autre terminal, `npm run demo` crée les deux comptes et prépare une invitation.
2. Dans Android Studio, ouvre le dossier qui contient `settings.gradle.kts` et `app/`. Dans le dépôt, il s’agit de `front/`. Sous Windows, privilégie une copie locale du projet Android. Garde le fichier `local.properties` de cette machine. Utilise JDK 21, Android SDK Platform 37 et un appareil virtuel à partir de l’API 26.
3. Lance **File → Sync Project with Gradle Files**, puis **Run → app**. La configuration utilise **Default Activity**. La variante `debug` installe **Flick-Flicks Local** (`app.flickflicks.local`) à côté de la release (`app.flickflicks`). Son activité est `app.flickflicks.MainActivity`. L’AVD contacte Auth, Firestore et Functions via `10.0.2.2` sur les ports 9099, 8181 et 5001.
4. Sur le premier émulateur, connecte-toi avec `alice` ou `alice@flick.test`. Sur le second, utilise `sam` ou `sam@flick.test`. Les deux comptes de démonstration ont le mot de passe local `Cinema123!`.

## Tester une soirée

- **Friends** permet de chercher un pseudo, de suivre un utilisateur et de répondre à une demande avec **✓** (accepter) ou **×** (refuser). Les amis qui se suivent mutuellement peuvent s’inviter.
- **Create a lobby** permet de choisir les invités et les filtres. Le pays détermine les plateformes disponibles. L’hôte peut aussi renommer la salle et modifier les filtres avant le vote.
- **Join a lobby** regroupe les invitations. La bannière en haut de l’application propose de répondre directement. La fermer laisse l’invitation disponible. L’hôte voit les réponses dans la salle d’attente.
- **Start voting** devient disponible à partir de deux membres. Chaque manche propose jusqu’à 50 films distincts selon les filtres. Touche une affiche pour lire le résumé. Glisse à gauche ou touche ✕ pour passer, à droite ou sur ✓ pour aimer. Les choix individuels restent privés.
- Un match affiche le film et les offres de visionnage. Sans accord, l’hôte peut modifier les filtres et lancer une seconde manche.
- **My lobbies** indique l’état de chaque soirée. L’hôte peut faire glisser une ligne à gauche ou choisir **Edit**, toucher la corbeille, puis confirmer la suppression pour tout le groupe.
- L’initiale du profil ouvre les réglages. Le nom affiché peut changer indépendamment du pseudo de connexion. La suppression du compte demande le mot de passe.

## Synchronisation de la salle

Firestore diffuse les changements en direct. Lorsque la salle est visible et que le flux reste silencieux, l’application vérifie la révision avec `getLobbyState` sur une connexion HTTPS indépendante. L’intervalle habituel en démo locale est de quatre secondes. Sur un projet distant, il passe à douze secondes en salle d’attente et vingt secondes pendant le vote. Le contrôle s’arrête en arrière-plan et au résultat final.

Si les deux connexions échouent, le dernier état reste affiché et l’application réessaie après 2, 4, 8 puis 16 secondes. **Refresh** permet de relire le lobby à la demande. Une réponse ancienne ne peut pas annuler une adhésion récente. Seul l’hôte peut démarrer la séance après confirmation d’au moins deux membres.

## Vérifications

Depuis le dossier Android, avec le wrapper Gradle du projet, lance les commandes suivantes. Sous PowerShell, remplace `./gradlew` par `.\gradlew.bat`.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

La seconde commande requiert un AVD de test et les émulateurs Firebase locaux. La suite installe l’application sur les appareils connectés et change de session. Utilise un AVD dédié pour préserver ta session de démonstration. Les tests multi-comptes créent leurs propres utilisateurs temporaires et les suppriment après chaque scénario.

Le test `LobbyRecoveryTest` coupe uniquement le flux Firestore du client hôte de test. Il vérifie une adhésion, le démarrage, le vote, le match puis la reconnexion. `LobbySyncTest` simule une panne des deux canaux et vérifie que les événements en retard ne font pas reculer la salle.

## Organisation

Dans `app/src/main/java/app/flickflicks/`, `MainActivity` gère le cycle de vie Android et les permissions. Le dossier `navigation/` contient les destinations, l’état observable et le ViewModel. Les écrans de `ui/` reçoivent des données et des actions. `model/` définit les données métier, `data/` gère les appels Firebase et les abonnements Firestore, et `notifications/` traite les messages FCM.

Pour tester les notifications Android locales, active **Push Notifications** chez le destinataire. Garde Flick-Flicks ouvert et envoie une demande depuis un autre compte. Le bandeau apparaît dans l’app et la notification reste dans le volet Android après la disparition du bandeau. Appuie ensuite sur **Accueil** et envoie une nouvelle demande ou une invitation de salon. Touche la notification du volet pour ouvrir la demande ou l’invitation. En debug, un service Android garde la connexion Firestore ouverte après la fermeture de l’écran. Une notification silencieuse indique que l’écoute est active. Désactiver **Push Notifications** ou se déconnecter arrête ce service. Les demandes en attente restent accessibles dans **Friends**.

La version de production reçoit les notifications via FCM. Le [guide du backend](../back/README.md) décrit la configuration Firebase.
