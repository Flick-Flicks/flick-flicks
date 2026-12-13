# Flick-Flicks

Flick-Flicks helps a group of friends pick a movie. Friends follow each other, accept an invitation to a movie night and vote privately. When everyone likes the same film, the group gets a match. If the first round ends without a match, the host can change the filters and start a second round.

## Run the local demo

You can test the whole backend on one computer with the Firebase Emulator Suite. The default setup uses fictional films and local accounts. It runs without a Firebase login, billing account, TMDB token or Android installation.

### 1. Install the prerequisites

Install **Node.js 24.12 or later in the 24.x series** with npm (the project pins **24.22.3** in `back/.nvmrc`) and **JDK 21**. Open a terminal in the project folder that contains `back/` and `front/`. If you received the ZIP, extract it first. On Windows, Ubuntu in WSL is the tested environment.

```sh
node --version
npm --version
java -version
```

### 2. Start Firebase in terminal 1

```sh
cd back
npm ci
npm run setup
npm start
```

Run the two install commands once per fresh checkout. The first launch needs internet access to download the Firebase emulators. Wait for **All emulators ready!** and keep this terminal open. Open the [local Firebase dashboard](http://127.0.0.1:4000) in your browser.

### 3. Test an invitation and a match in terminal 2

Open a second terminal at the project root and run:

```sh
cd back
npm run demo
npm run demo -- --round
```

| Command | What to look for |
| --- | --- |
| `npm run demo` | Alice and Sam follow each other. Alice invites Sam to **Soirée entre amis**. In the dashboard, open **Firestore → invitations** and select the ID printed in the terminal. Its `status` is `PENDING`. |
| `npm run demo -- --round` | In a separate night called **Deuxième chance**, Sam accepts. Both users pass in round one and like the same film in round two. The terminal prints the winner and a `groupId`. Open **Firestore → groups → that ID** and check `round = 2`, `status = MATCHED` and `matchedMovieId`. |

With the built-in catalogue, the winning title is **La Carte des étoiles** and its example subscription provider is **Ciné Démo**. Running the round demo again shows the saved result. In **Authentication**, you can see `alice@flick.test` and `sam@flick.test`. Both use the local demo password `Cinema123!`. Invitation records and votes run in the emulators, and phone push delivery is simulated.

## Run the automated tests

From `back/`, run:

```sh
npm test
```

This compiles the TypeScript functions and runs unit and integration tests. The suite starts its own emulators on separate ports, so the demo can stay open. It covers invitation permissions, duplicate requests, private votes, second-round isolation and streaming availability. For a quicker unit-only check, run `npm run test:unit`.

## Stop, resume or troubleshoot

- **Stop the demo** with **Ctrl+C** in terminal 1. A plain `npm start` starts with an empty database on the next launch. To save a session, start it with `npm start -- --export-on-exit ../demo-data`. After that first export, use `npm start -- --import ../demo-data --export-on-exit ../demo-data` to resume it.
- **If the dashboard is empty**, run the demo commands in terminal 2. Look in the local dashboard for project `demo-flick-flicks`.
- **If a connection fails**, check that terminal 1 says the emulators are ready. The demo uses ports `4000` (dashboard), `9099` (Auth), `8181` (Firestore) and `5001` (Functions). If one is already in use by a running Flick-Flicks demo, reuse that instance.
- **To use live TMDB movies**, start the backend once, then edit `back/functions/.secret.local`. Replace `fixture-only` in `TMDB_READ_TOKEN=fixture-only` with your TMDB **API Read Access Token**. Keep this file private, restart the emulators and start a fresh movie night. Existing nights keep their saved selections.
- **To refresh movie genres**, run `npm run catalog:sync` from `back/` while Firebase is running. Open the `movieCatalog` collection in Firestore to see the French and English names with their TMDB identifiers. The app also refreshes the lists on demand after 24 hours. [TMDB movie genres](https://developer.themoviedb.org/reference/genre-movie-list)

## Run the Android app

1. Start Firebase as described above. Run `npm run demo` in `back/` to create the `alice` and `sam` accounts, make them friends and send Sam an invitation.
2. Open `front/` in Android Studio. Use JDK 21 for Gradle, install Android SDK Platform 37 and choose an Android Virtual Device running API 26 or newer. The Android emulator reaches Firebase on the host at `10.0.2.2`.
3. Run the `app` configuration with the `debug` variant. Android installs **Flick-Flicks Local** alongside the production app. Sign in as `sam` with `Cinema123!` and select **Join a lobby** to see the invitation. Sign in as `alice` on a second emulator, or switch accounts in **Settings**. The host can open the room from **My lobbies** and start voting after Sam joins.
4. Each round offers up to 50 different films. Narrow filters can yield a shorter selection. Swipe left or tap **✕** to pass. Swipe right or tap **✓** to like. Both participants see the match when they like the same film. If the first round finishes without a match, the host can start a second round. To open a completed second-round match directly, run `npm run demo -- --round` and select **Deuxième chance** from **My lobbies**.

Open **Friends** from the home screen to follow someone back. Hosts see players and invitation responses in the waiting room. Tap a poster to toggle the synopsis.

An incoming invitation appears at the top of the open app with **Accept** and **Decline**. Closing the banner keeps the invitation in **Join a lobby**, where the recipient can decline it directly. In **My lobbies**, the owner can swipe a lobby to the left, tap the red trash button and confirm deletion for all members. **Edit** also exposes the trash buttons.

In **Create a group**, use **Category** to pick a genre or **More filters** to combine genres, country, streaming services, runtime, release year, original language and rating. Changing the viewing country refreshes the list of services. The host can edit the same filters in a waiting lobby or before round two.

Build the installable APK from `front/` with `./gradlew :app:assembleDebug` (`gradlew.bat :app:assembleDebug` on Windows). The APK is at `front/app/build/outputs/apk/debug/app-debug.apk`. With the Android emulator and Firebase running, `./gradlew :app:connectedDebugAndroidTest` exercises the host and guest journeys, including account creation, username sign-in, mutual following, category selection, private invitation acceptance, voting, matching and profile editing.

See the [Android client guide (French)](front/README.md) for Windows setup and test details.

### Source layout

- `front/app/src/main/java/app/flickflicks/ui/` contains the Compose screens, shared components and theme. Screen functions take UI state and callbacks.
- `navigation/` contains the destinations, ViewModel and observable UI state. `data/` handles Firebase and `model/` contains typed account, lobby and film data. The Android UI collects state with the lifecycle-aware Compose API. [Android architecture recommendations](https://developer.android.com/topic/architecture/recommendations)
- `back/functions/src/` contains the Cloud Functions and the rules of a movie night. See the function inputs and Firestore subscriptions in the [backend API reference](back/README.md).

### Connect a deployed Firebase project

Register `app.flickflicks` in the project's Firebase console. In the ignored file `front/app/src/release/res/values/firebase_config.xml`, declare `google_app_id`, `google_api_key`, `project_id` and `gcm_defaultSenderId` as string resources containing the Android app ID, API key, project ID and project number from its Firebase configuration. Enable email/password authentication and deploy the Functions and Firestore rules to the same project. Configure `AUTH_PROJECT_API_KEY` for username sign-in and `TMDB_READ_TOKEN` for the film catalogue as described in the [backend setup](back/README.md).

The app uses real FCM with a deployed Firebase project. The emulators simulate delivery and keep the private inbox functional. Film posters come from the live catalogue when available. The demo's original photographic backgrounds are bundled in `res/drawable-nodpi/demo_posters.webp`, generated with ImageGen for the tram at night, observatory, morning platform and radio studio fixtures.
