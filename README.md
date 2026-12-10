# Flick-Flicks

Flick-Flicks helps a group of friends pick a movie. Friends follow each other, accept an invitation to a movie night and vote privately. When everyone likes the same film, the group gets a match. If the first round ends without a match, the host can change the filters and start a second round.

## Run the local demo

You can test the whole backend on one computer with the Firebase Emulator Suite. The default setup uses fictional films and local accounts. It runs without a Firebase login, billing account, TMDB token or Android installation.

### 1. Install the prerequisites

Install **Node.js 24** with npm (the project pins **24.22.3** in `back/.nvmrc`) and **JDK 21**. Open a terminal in the project folder that contains `back/` and `front/`. If you received the ZIP, extract it first. On Windows, Ubuntu in WSL is the tested environment.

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

## Android client and source layout

The Firebase backend lives in `back/`. The Kotlin and Jetpack Compose client lives in `front/` and follows the Figma mock-up. To try it, keep the emulators running, open `front/` in Android Studio (Android SDK Platform 37) and run the app on an Android Virtual Device (API 26 or newer). Sign in as `alice@flick.test` with `Cinema123!`, or create an account with **Sign up**. The app covers sign-up with a username, friends, invitations, filters, swipe voting, the second round and where to watch the winning movie. The Android emulator reaches the host through `10.0.2.2`. See the [Android client guide (French)](front/README.md) for screens and tests.

For function parameters and Firestore subscriptions, see the [backend API reference (French)](back/README.md). The entry point for Cloud Functions is [back/functions/src/index.ts](back/functions/src/index.ts).
