# Unconfirmed

An Android game about investigating cryptids. The player picks a sighting from their state's paper, then explores to turn up clues, either walking in any direction or scouting with an on-screen stick. As they go, the screen shows a first-person cartoon scene of the place the case is set in. They name the creature, then photograph it in an encounter, and the result goes in their field journal.

The app is fully offline: Kotlin with Jetpack Compose, no backend, no map data. The website and privacy policy are in `docs/`, served by GitHub Pages.

## Getting started

You need Android Studio (for the SDK and its bundled JDK) and [just](https://github.com/casey/just).

1. **JDK.** Gradle can't run on the system's Java 27. The `justfile` uses Android Studio's bundled JDK (`/opt/android-studio/jbr`) unless `JAVA_HOME` is already set. Set `JAVA_HOME` yourself to run `./gradlew` directly.
2. **Contact address (optional for development).** `GAME_CONTACT` is read at build time. MET Norway needs it for weather requests, and it's the address for the "Request a cryptid" link. Without it the game shows clear skies and hides the link. Use the game's own address, not a personal one, and keep it out of the repo by setting it in your shell profile or `.envrc`:
   ```sh
   export GAME_CONTACT=game@example.com
   ```
   Android Studio only sees it if it was launched from that shell, or if you add it to the Gradle run configuration.
3. Start an emulator (`just emulator`) or connect a phone, then run `just install`.

## Everyday tasks

Run `just` to list every task. The common ones:

| Task | What it does |
|---|---|
| `just check` | ktlint, Android Lint, unit tests, then a debug build. CI runs the same thing (`.github/workflows/check.yml`). |
| `just build` | Build the debug APK |
| `just test` | Run the unit tests |
| `just lint` / `just format` | Check Kotlin style / fix what ktlint can |
| `just install` | Install the debug build |
| `just reinstall` | Uninstall, then install the debug build. Use it when a release build is in the way. Wipes saved progress. |
| `just gps 47.608 -122.335` | Set the emulator's GPS position |
| `just gps-off` | Undo `just gps`, so the emulator's own GPS and location panel work again |
| `just fire` | Start a Fire-tablet stand-in emulator (no Google services, no geocoder) |

## Project layout

```
app/       Android client: Compose UI, location, weather, sound, ads
shared/    Plain Kotlin game rules, cases and content, with unit tests
tools/     Python scripts: creature art, catalog, state borders, store publishing
docs/      Public website and privacy policy (GitHub Pages)
research/  Cryptid research: one file per creature, candidates and rejects too (just cryptid-ideas)
third_party/  Font licences
```

Game logic belongs in `shared/` (package `app.unconfirmed.shared`). It has no Android dependencies, so it can be tested on the JVM. `app/` (package `app.unconfirmed.game`) holds the UI and platform code, with `GameViewModel.kt` tying the two together.

Key places in `shared/`:

- **Cases and creatures:** `Case.kt`, `Cases.kt`, `RegionalCases.kt`, `MoreRegionalStories.kt`, `AlaskaHawaiiCases.kt`, `Regional.kt`, `CreatureLore.kt`, `Traits.kt`
- **The walk:** `Movement.kt` (distance, and blocking play at driving speed), `Search.kt` (a clue about every 150 m, always by 400 m), `Trail.kt` (suggested direction), `Signs.kt`, `Landmark.kt`, `Scare.kt`, `Wildlife.kt`
- **Hidden state:** `Heat.kt` (how close the creature is), `Presence.kt` (how the player feels it), `Bait.kt`, `FieldKit.kt`
- **Progress:** `Journal.kt`, `Fame.kt`, `Neighbors.kt` (which states' papers send reports as fame grows), `FalseReports.kt`
- **World:** `StateBorders.kt`, `Sky.kt`, `Biome.kt`, `Soundscape.kt`

Heat, presence and fame are worked out from what's already saved, never stored as numbers of their own.

## How the game works

**Location.** The game ships the US state borders (`shared/src/main/resources/state_borders.bin`, built from Census Bureau data by `tools/state_borders.py`) and finds the player's state on the device. If it can't, the player picks a state on a map or says they're outside the US, where the case list is empty. Only foreground location is used.

**The scene.** `ui/FirstPersonScene.kt` draws the case's setting on a Compose Canvas. It pans as the phone turns and follows the time of day and the weather. The scene matches the lead, not the answer, so it never gives the deduction away.

**Clue pictures.** `ui/ClueArt.kt` draws each clue in code, and a picture shows only the trait the clue gives. Two suspects that share a trait get the same picture, so a picture never settles more than the clue's words do.

**Photos.** Encounter photos aren't saved as images. Each keeps what the scene needs to redraw that moment (camera and creature positions, stride, time, weather, screen size), and the journal redraws them.

**Sound.** The music is generated as it plays by `Soundscape.kt`: drone, minor chords, wind and music-box bells, with a heartbeat in encounters. It plays at media volume while the game is on screen, and stays off if other audio is already playing. `just soundscape` renders a minute to `shared/build/soundscape-preview.wav`.

**Options.** These are under the journal's Options tab: sound, false reports, Request a cryptid, About, and **traveler mode**. Traveler mode lets a player read another state's paper and take its cases, while clues still come from walking where they really are.

## Creature art

Creature art is drawn in code. Each creature is a rig in `tools/cryptid_frames.py`. Run `python3 -B tools/cryptid_frames.py` to rewrite the vector drawables (`app/src/main/res/drawable/cryptid_*`) and `ui/CreatureFrames.kt`. Add `--preview DIR` to also write SVGs. Always use `-B`, because `tools/__pycache__/` holds a tracked file.

- `just preview bigfoot` opens one creature's animation in the browser.
- `just cryptid-catalog` opens a page of every creature: its art, range, cases and lures. It also lists the gaps, such as creatures with no case, no lure or borrowed art, and states with no creature of their own.
- `just encounter bigfoot` installs the debug build and loops a creature's encounter. `just cryptids` lists the ids. To see an encounter in one case's own scenery, pass a case id: `adb shell am start -n app.unconfirmed.game/.MainActivity --es debugEncounter tree-stand-al`.
- `just clues` shows every clue picture on one page.

## Debug builds

- A **+25m** button counts as walking 25 m, so a case can be played sitting down. Turn it on in Options.
- The case list prints every state's papers, one pile per state.
- Tap the field readout to cycle the weather, and long-press it to cycle the time of day.
- Ads use Google's test banner unit, so they're safe to tap.

## Releasing

### One-time setup

**Upload key.** Run `just keystore` and back up `upload-key.jks` and its password outside the project. Play App Signing holds the real signing key. Then create `keystore.properties` at the project root:

```properties
storeFile=upload-key.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

**Google Play.** In the Google Cloud console, enable the *Google Play Android Developer API* and create a service account with no Cloud roles. Save a JSON key as `play-service-account.json` at the project root, or set `PLAY_CREDENTIALS` to its path. In the Play Console, invite the service account's email and give it *Release apps to testing tracks*. Add *Release to production…* if it should publish to production. A new service account can take up to a day to work.

**Amazon Appstore.** In the Amazon developer console, create a security profile under *App Submission API*. Export its Client ID and Secret along with the game's App ID:

```sh
export AMAZON_APP_ID=amzn1.devportal.mobileapp.…
export AMAZON_CLIENT_ID=amzn1.application-oa2-client.…
export AMAZON_CLIENT_SECRET=…
```

All of these secrets are in `.gitignore`. Never commit them.

### Each release

1. Raise `versionCode` and set `versionName` in `app/build.gradle.kts`.
2. Add a `## <versionName>` entry to the top of `CHANGELOG.md`: a few lines on what players will notice, 500 characters at most. `just release-notes` checks it.
3. Play a release build through a whole case (`just install-release`). It's shrunk with R8, so it can break where debug doesn't.
4. Publish:
   - `just publish-play` uploads the bundle and R8 mapping to the internal track. Pass a track (`just publish-play production`), and add `draft` to roll it out by hand.
   - `just publish-amazon` uploads the signed APK to the upcoming version. Then press Submit in the console, or pass `submit` to send it straight to review. It handles one APK per version.
   - `just publish` does both.

`just bundle` builds the `.aab` alone, into `app/build/outputs/bundle/release/`. Every release task stops if `GAME_CONTACT` isn't set or the changelog doesn't match `versionName`.

## Ads

The newspaper's front page has an AdMob banner (`ui/AdSlot.kt`). The app and unit IDs are in `app/build.gradle.kts`. `Ads.kt` runs Google's User Messaging Platform consent check at launch, and ads start only once consent allows them. Until a banner fills, the slot shows one of the paper's made-up classifieds. Where the law requires it, the About screen has a "Privacy choices for ads" button. Never tap live ads in a release build, because AdMob can suspend the account for it.

## Support

If you enjoy Unconfirmed, you can [buy me a coffee](https://buymeacoffee.com/mikemurray86).
