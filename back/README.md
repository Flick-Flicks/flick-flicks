# Flick-Flicks · Backend Firebase

L’utilisateur choisit un pseudo après son inscription. Alice cherche Sam, le suit et Sam la suit en retour. Alice crée une soirée, règle les filtres et invite Sam par son pseudo. Sam reçoit une invitation privée et choisit de l’accepter ou de la refuser. Seule une acceptation l’ajoute au groupe. Les opérations ci-dessous s’appellent depuis une session Firebase Authentication.

## Lancer et tester sous Ubuntu

Depuis le dossier `back/`, utilise Node.js 24.12 ou plus récent dans la branche 24 et Java 21+. Sur le PC WSL déjà préparé :

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PWD/../.local/tools/node_modules/.bin:$PATH"
npm test
```

Sur un clone neuf, lance d’abord `npm ci` puis `npm run setup`. `npm run test:unit` compile et teste la logique sans serveur. `npm test` exécute aussi les scénarios avec Auth, Firestore, Functions et leur déclencheur. La suite utilise le projet jetable `demo-flick-flicks-tests` sur les ports 19099, 18181 et 15001. Elle peut tourner pendant la démo.

Pour la démo persistante, lance `npm start -- --import ../demo-data --export-on-exit ../demo-data` si le serveur n’est pas déjà démarré. La console est sur http://127.0.0.1:4000. Depuis un second terminal dans `back/`, `npm run demo` prépare deux comptes de test, leur suivi mutuel et une invitation de la soirée « Soirée entre amis ». Alice utilise alice@flick.test et Sam utilise sam@flick.test, mot de passe local Cinema123!. L’invitation reste en attente de la décision de Sam. Dans Firestore, la collection `invitations` montre son état.

## Contrat des fonctions

Pour voir les deux tours dans la démo locale, lance `npm run demo -- --round` depuis `back/`, avec les émulateurs déjà démarrés. Cette commande fait jouer Alice et Sam dans une soirée distincte nommée « Deuxième chance ». Tous deux passent au premier tour puis aiment le même film au deuxième. La commande affiche le titre, les offres et l’identifiant de la soirée. La relancer retrouve le même résultat.

Les noms et les paramètres sont sensibles à la casse. Les codes d’erreur Firebase permettent notamment de distinguer un pseudo occupé (`already-exists`), un pseudo inconnu (`not-found`), un rôle insuffisant (`permission-denied`) et une soirée déjà commencée (`failed-precondition`).

| Fonction | Entrée | Résultat |
|---|---|---|
| createProfile | username | Réserve le pseudo et renvoie sa forme canonique. Exemple : « Cine_Sam » devient « cine_sam ». Un deuxième appel identique réussit. |
| searchUser | username | Recherche exacte, insensible à la casse. Réponse : username, isSelf, following, followsYou. |
| setFollow | username, following (booléen) | Suivre ou cesser de suivre. Réponse : username, following, followsYou, friends. Deux suivis réciproques forment une amitié. Retirer un ami supprime les deux liens. Annuler une demande envoyée la retire aussi chez son destinataire. |
| createGroup | name, filters et requestId facultatifs | Enregistre la soirée et ses filtres dans la même transaction. Renvoie groupId. Réutiliser le requestId lors d’une relance réseau. |
| getLobbyState | groupId et knownRevision facultatif | Lecture réservée aux membres. Si la révision correspond, renvoie uniquement revision. Sinon, renvoie aussi group, les invitations envoyées par l’hôte en attente ou les identifiants des films déjà votés par l’appelant pendant la manche. |
| renameGroup | groupId, name | Renomme la soirée en attente et actualise le libellé de ses invitations en attente. Renvoie name. |
| deleteGroup | groupId | Le propriétaire supprime la soirée pour tous les membres, même après le début du vote ou un match. Les invitations en attente expirent. Le serveur nettoie ensuite les votes et les décomptes des deux tours. Une relance par le propriétaire renvoie aussi deleted. |
| inviteFriend | groupId, username | Le propriétaire invite un ami mutuel. Renvoie invitationId et status. Un renvoi dans la même soirée retrouve la décision existante. |
| respondToInvitation | invitationId, accept (booléen) | Le destinataire accepte ou refuse. Renvoie groupId et status. Accepter exige que la soirée soit ouverte et l’amitié toujours réciproque. |
| setPushDevice | token, enabled (booléen) | Associe le jeton FCM de cet appareil au compte connecté ou le désassocie. Renvoie enabled. |
| getCatalogOptions | region facultatif (FR par défaut), language facultatif (fr-FR par défaut ou en-US) | Listes genres et providers avec id et name. La liste des plateformes dépend du pays. |
| updateGroupFilters | groupId, filters | Le propriétaire remplace les critères de la soirée en attente. Un objet vide réinitialise les critères. Renvoie filters. |
| startSession | groupId | Le propriétaire lance avec au moins deux membres. Renvoie status, matchedMovieId et movieCount. Les invitations encore en attente expirent. |
| startNextRound | groupId, filters facultatif | Lance le deuxième et dernier tour après un premier tour sans match. Renvoie round, status, movieCount et matchedMovieId. |
| submitSwipe | groupId, movieId, choice (like ou pass) | Vote définitif, rejouable à l’identique. Renvoie status et matchedMovieId. L’unanimité termine la soirée. |
| getMatchAvailability | groupId | Un membre consulte les offres pour le film gagnant dans le pays de la soirée. Renvoie movieId, region, providers, link et attribution. |

Le pseudo canonique est unique, comporte 3 à 24 caractères parmi les lettres ASCII, chiffres et soulignés et contient au moins une lettre. Une invitation peut être PENDING, ACCEPTED, DECLINED ou EXPIRED. Un refus est définitif pour cette soirée. Au maximum 200 invitations peuvent y rester en attente simultanément, ce qui permet de toutes les fermer dans la transaction de démarrage ou d’annulation.

### Reprise après une coupure

Les fonctions qui modifient une soirée passent par `updateGroup` dans `common.ts`. La révision augmente dans la même transaction que les changements. Une soirée créée avant cette mise à jour commence à la révision zéro. Aucun import de données n’est nécessaire.

Le client peut appeler `getLobbyState` indépendamment du flux Firestore. Une lecture complète renvoie les données de la salle et, selon le rôle et la phase, `sent` (destinataire et statut des invitations émises par l’hôte connecté) ou `votedIds` (identifiants uniquement, pour le compte connecté et la manche courante). La lecture vérifie l’appartenance avant de comparer les révisions. Déployer les fonctions ensemble avant de distribuer le client mis à jour.

### Lectures temps réel destinées au mobile

- Profil personnel : document `profiles/{monUid}`. Un document absent après la connexion indique qu’il reste à choisir un pseudo. Cela vaut aussi pour les anciens comptes.
- Répertoire personnel : collection `profiles/{monUid}/connections`. Chaque entrée fournit le pseudo du partenaire, `following` et `followsYou`. Les deux vrais désignent un ami. Les deux sens du lien sont mis à jour atomiquement.
- Boîte d’invitations : écouter la collection `invitations` avec `where("recipientUid", "==", monUid)`. Afficher les documents PENDING avec senderUsername et groupName. L’identifiant du document est l’invitationId à utiliser pour la réponse. La lecture du groupe devient autorisée après acceptation.
- Invitations envoyées — dans une salle en attente, l’hôte filtre `invitations` par `senderUid == monUid` et `groupId == id`. Le statut de chaque destinataire est actualisé sans renvoyer d’invitation. Seuls l’expéditeur et le destinataire peuvent lire leur invitation. Seul le destinataire peut y répondre via la fonction.
- Mes soirées : `groups` filtré par `members array-contains monUid`. Écouter `groups/{groupId}` pour les films, le résultat et le numéro du tour. Pour retrouver ses votes, lire `groups/{groupId}/votes/{monUid}` au premier tour ou `groups/{groupId}/rounds/2/votes/{monUid}` au deuxième. L’absence du champ `round` dans une ancienne soirée correspond au premier tour.
- Les écritures passent par les fonctions. La recherche publique authentifiée renvoie seulement le pseudo et l’état de la relation. Les jetons, l’index des pseudos, les totaux privés et le cache du catalogue sont réservés au serveur.

### Filtres et catalogue

Exemple de confirmation : `updateGroupFilters({groupId, filters:{genres:[35,18], maxMinutes:115, yearFrom:2015, originalLanguage:"fr", minRating:7, region:"FR", providers:[8]}})`.

Les genres sont combinés avec OU, comme les plateformes ; les différentes familles de filtres se cumulent. La note minimale exige aussi 50 votes TMDB. La plateforme se vérifie dans le pays demandé pour la disponibilité sur abonnement. En l’absence de résultat, le serveur garde la soirée en attente pour permettre d’élargir les critères.

Les choix cochés peuvent être confirmés en une seule requête. Le serveur conserve la liste des options TMDB pendant 24 h et chaque page de recherche pendant 15 min. Chaque tour propose jusqu’à 50 films distincts. Quand les critères donnent moins de résultats, le tour conserve les films disponibles. Le deuxième tour exclut tous les films du premier. Les salons ayant déjà commencé gardent leur sélection enregistrée. Le catalogue de démonstration contient 100 films fictifs. En développement, `functions/.secret.local` accepte le jeton de lecture TMDB ou `fixture-only`. En production, le secret est `TMDB_READ_TOKEN`.

Depuis `back/`, avec les émulateurs actifs, `npm run catalog:sync` remplit les documents Firestore `movieCatalog/genres-fr-FR` et `movieCatalog/genres-en-US` dans `demo-flick-flicks`. Chaque document contient la liste complète des identifiants et des libellés, sa langue, sa source et la date de lecture en millisecondes Unix. La commande peut être relancée. Avec un jeton TMDB, elle recharge les deux langues depuis l’API. En mode `fixture-only`, le premier appel dispose des 19 genres livrés avec la démo. Le client lit le catalogue via `getCatalogOptions`, qui peuple aussi le document manquant et rafraîchit à la demande les données TMDB âgées de plus de 24 h. [Liste officielle des genres de films TMDB](https://developer.themoviedb.org/reference/genre-movie-list)

### Deuxième tour et résultat

Quand le premier tour arrive à `FINISHED_NO_MATCH`, le propriétaire peut appeler `startNextRound({groupId})` pour garder les critères, ou `startNextRound({groupId, filters:{region:"FR"}})` pour remplacer les filtres. Un objet vide rétablit les critères par défaut, pays FR compris. Les participants restent les mêmes. Le serveur exclut les films du premier tour, remet les compteurs à zéro et isole les votes. Si la sélection est épuisée, il renvoie `failed-precondition` et le propriétaire peut élargir les critères. Deux appels simultanés ouvrent un seul tour. Un appel répété après son ouverture renvoie son état courant.

Après `MATCHED`, appeler `getMatchAvailability({groupId})` depuis le compte d’un participant. Chaque entrée de `providers` contient `id`, `name` et `type`. Les types possibles sont `flatrate` (abonnement), `free` (gratuit), `ads` (avec publicité), `rent` (location) et `buy` (achat). Une réponse avec `providers: []` signifie qu’aucune offre n’est répertoriée dans ce pays. L’erreur `unavailable` invite à réessayer plus tard. Le résultat TMDB est conservé 24 h par film et pays. L’application doit afficher l’attribution JustWatch fournie avec les offres réelles. Le champ `link` mène à la page de disponibilité TMDB du pays lorsqu’elle existe. [Documentation des offres TMDB et attribution](https://developer.themoviedb.org/reference/movie-watch-providers)

### Notifications hors de l’application

La création du document d’invitation déclenche `notifyInvitation`. En production, le serveur utilise Firebase Cloud Messaging et envoie aux appareils enregistrés du destinataire une notification Android accompagnée des données `type=groupInvitation`, `invitationId` et `groupId`. La notification système contient un texte générique ; les détails sont relus dans la boîte privée. Le même identifiant sert de tag Android en cas de nouvelle livraison. Les jetons signalés comme invalides sont retirés. Une erreur transitoire est propagée pour permettre une nouvelle tentative. La boîte d’invitations reste disponible même si la remise push échoue.

L’intégration Android attendue comprend l’enregistrement du jeton après connexion et à son renouvellement, la désinscription avant déconnexion, l’autorisation de notification sur Android 13+ et l’ouverture de la boîte d’invitations lors d’un appui. Accepter ou refuser repasse toujours par la fonction authentifiée. Pour une livraison sur téléphone, le serveur déployé et l’application doivent partager le vrai projet Firebase, avec FCM actif et un compte de service autorisé à envoyer. [Configurer Android pour FCM](https://firebase.google.com/docs/cloud-messaging/android/client) · [Réception des notifications](https://firebase.google.com/docs/cloud-messaging/android/receive-messages)

Dans les émulateurs, le déclencheur et la sélection des appareils s’exécutent réellement ; seul le transport FCM est remplacé par une remise simulée. Les tests contrôlent aussi les jetons périmés, les erreurs transitoires et la déduplication des tentatives déjà confirmées. Ils ne constituent pas un essai de livraison sur un téléphone.

### Configuration du projet Firebase déployé

Active la connexion e-mail et mot de passe dans Firebase Authentication. La connexion par pseudo vérifie le mot de passe auprès de Firebase Authentication et renvoie un jeton personnalisé. Pour utiliser le pseudo en production, ajoute `AUTH_PROJECT_API_KEY` dans `functions/.env.<project-id>` avec la clé API Web du projet. Le compte de service de la fonction doit pouvoir appeler `iam.serviceAccounts.signBlob` pour signer le jeton. La configuration de l’application Android utilise le même projet. [Jetons personnalisés Firebase](https://firebase.google.com/docs/auth/admin/create-custom-tokens)

### Anciennes soirées

Les membres des soirées existantes conservent l’accès à leurs données. Les nouveaux participants passent par une invitation privée acceptée par le destinataire. Les anciens comptes peuvent se connecter par e-mail et compléter leur profil s’ils n’ont pas encore de pseudo.
