# Unconfirmed

An Android game about investigating cryptids on foot. While you investigate, the screen shows a first-person cartoon scene of the kind of place the case is set in. Clues turn up as you walk, in any direction.

## Build and test

Tasks run through [just](https://github.com/casey/just). Run `just` to list them all:

```sh
just check      # Linters, tests and the debug APK
just build      # Debug APK only
just test       # Game rules, cases and clue trail
just lint       # ktlint and Android Lint
just format     # Fix the Kotlin style problems ktlint can fix
just install    # Install on a connected phone or emulator
just cryptids   # List the creature ids just encounter takes
just encounter bigfoot  # Go straight to a creature's encounter
just soundscape # Render a minute of the music to listen to
```

Gradle can't run on the system's Java 27, so the `justfile` uses Android Studio's bundled JDK unless `JAVA_HOME` is already set. To run `./gradlew` directly, set `JAVA_HOME=/opt/android-studio/jbr` first.

`GAME_CONTACT` is the game's contact address, read when you build. Debug and release builds use it in two places:

- **Weather.** MET Norway refuses requests without a contact, so without it the game shows clear skies.
- **Request a cryptid.** Players write to this address from the case selection screen. Without it, the link is hidden.

Use the game's own address, not a personal one, since players will see it. Set it in your shell profile (or an `.envrc`, which is in `.gitignore`) so the address never goes into the project:

```sh
export GAME_CONTACT=you@example.com
```

Android Studio only sees the variable if it was started from a shell where it's set, or if you add it to the Gradle run configuration.

## Release builds

Google Play takes a signed app bundle. Play App Signing holds the real signing key, and you sign uploads with your own upload key.

1. Run `just keystore` once. It asks for a password and your details, and writes `upload-key.jks`. Back this file and its password up outside the project. Losing it means asking Google to reset the upload key.
2. Create `keystore.properties` at the project root:
   ```properties
   storeFile=upload-key.jks
   storePassword=...
   keyAlias=upload
   keyPassword=...
   ```
3. Set `GAME_CONTACT` to the game's contact address (see above). `just bundle` stops if it isn't set.
4. Run `just bundle`. The `.aab` lands in `app/build/outputs/bundle/release/`.

Both files are in `.gitignore`. Raise `versionCode` in `app/build.gradle.kts` before every upload. Add an entry for the new `versionName` to the top of `CHANGELOG.md`: a few lines on what players will notice, not every change. `just release-notes` prints it in the form the Play Console's release notes box takes. Release builds are shrunk with R8, so play a release build through a whole case before uploading it.

## Publishing

`just publish-play` and `just publish-amazon` build the release, take the notes from the top of `CHANGELOG.md`, and upload. Both stop before building if the changelog's newest entry isn't for the current `versionName`. `just publish` runs both. The scripts are `tools/publish_play.py` and `tools/publish_amazon.py`, run with `uv`, which fetches their few Python packages itself.

### Google Play

`just publish-play` uploads the bundle and its R8 mapping file, puts it on the internal track, and rolls it out to that track's testers. Pass a track to go elsewhere (`just publish-play production`), and add `draft` to leave the release for you to roll out in the Play Console (`just publish-play production draft`).

It signs in as a Google Cloud service account. Set one up once:

1. In the [Google Cloud console](https://console.cloud.google.com/), pick or create a project, and enable the **Google Play Android Developer API** for it.
2. Under IAM & Admin → Service accounts, create a service account. It needs no Cloud roles. Open it, go to Keys → Add key → Create new key → JSON, and save the file as `play-service-account.json` at the project root. It's in `.gitignore`. To keep it elsewhere, set `PLAY_CREDENTIALS` to its path.
3. In the Play Console, go to Users and permissions → Invite new users, and invite the service account's email address. Under App permissions, add the game, and give it **Release apps to testing tracks**, plus **Release to production, exclude devices, and use Play App Signing** if it should publish to production.

A new service account can take up to a day before Play accepts it.

### Amazon Appstore

Amazon takes the signed APK, not the bundle. `just publish-amazon` uploads it to the version waiting in the Amazon developer console (or starts one), and sets its Recent changes. Then look it over in the console and press Submit. `just publish-amazon submit` sends it to review straight away instead.

It signs in with a Login with Amazon security profile. Set one up once:

1. In the [Amazon developer console](https://developer.amazon.com/), go to Apps & Services → API Access → App Submission API, and create a new security profile (or pick one).
2. Under the profile's Web Settings, note the **Client ID** and **Client Secret**.
3. Open the game in the console. Its App ID (`amzn1.devportal.mobileapp.…`) is on the app's page.
4. Export all three, for example in `.envrc`:
   ```sh
   export AMAZON_APP_ID=amzn1.devportal.mobileapp.…
   export AMAZON_CLIENT_ID=amzn1.application-oa2-client.…
   export AMAZON_CLIENT_SECRET=…
   ```

The script handles one APK per version. If the console's upcoming version has several, remove the extras first.

## Ads

The newspaper's front page has an AdMob banner slot (`ui/AdSlot.kt`). The AdMob app ID and the banner unit ID are in `app/build.gradle.kts`. Debug builds use Google's test banner unit, so you can tap their ads safely. Never tap the live ads in a release build, because AdMob can suspend the account for it.

Each launch, Google's User Messaging Platform checks whether the player must be asked about ads, and shows the consent form if so (`Ads.kt`). Ads start only once consent allows them. Until a banner loads, or when none fills, the slot shows one of the paper's made-up classifieds. Where the law requires it, the About screen (under Options) has a "Privacy choices for ads" button. The consent form itself is set up in the AdMob console under Privacy & messaging.

## Where it works

Anywhere, on any device, with or without a connection. The game ships the US state borders (`shared/src/main/resources/state_borders.bin`, built from Census Bureau data by `tools/state_borders.py`) and works out which state you're in on the device, then offers the cases reported there. When the game can't tell, because location is off, there's no fix, or the fix is outside every state, the player picks their state on a map instead, or says they're outside the US. Outside the US, or in a state with no cases yet, the list is empty.

Saves from the old map version can't be loaded. An open or paused case from before this change is dropped, but the journal is kept.

## Sound

The music isn't recorded. `shared/.../Soundscape.kt` makes it up as it plays: a low drone, slow minor chords that slide into one another, wind, and stray music-box bells. In an encounter a heartbeat and a high tremolo come in. A clue turning up plays a short cue of rising bells, and the music dips under it. Run `just soundscape` to render a minute of it to `shared/build/soundscape-preview.wav`.

It plays at the phone's media volume, only while the game is on screen. The ringer's silent and vibrate settings don't affect it. If something else is already playing when the game opens, like a podcast, the music stays off and only the clue cue sounds. "Sound: on" at the foot of the case list turns it all off.

## Clue pictures and photos

Each clue comes with a picture drawn in code by `ClueArt.kt`: the sample in an evidence bag, prints in mud beside a ruler, the recording's trace, a trail-cam still or the witness's sketch. A picture shows only the trait the clue gives, so two suspects that share a trait get the same picture. All hair is the same dark tuft, for example. A picture never settles more than the clue's words do.

Photos from an encounter aren't saved as images. Each one keeps what the scene needs to draw that moment again: where the camera and the creature were, its stride, the time of day and weather, and the size of the screen. The journal redraws the viewfinder's square from that. The best photo goes on the creature's page, and every shot goes on the case's field report. Tap a shot to see it large. Entries filed before this change have no photos and keep the old stand-in picture.

## Options and traveler mode

Sound, Request a cryptid and About live on the Options page, reached from the field journal's Options button. Options also has **traveler mode**, in every build and off by default. With it on, the player picks a state to read the paper from and takes its cases as if they were there. Clues still turn up by walking wherever they really are. The choice is kept between launches, and turning traveler mode off brings them home.

## Debug builds

- The **+25m** button in the investigation counts as walking 25 m, so a case can be played sitting down. A clue always turns up within 400 m. Turn it on under Options, at the back of the field journal.
- The case list also prints every other state's papers, one pile per state. Scroll up or down to move between them.
- Tap the field readout to cycle the weather, and long-press it to cycle the time of day.
- To go straight to a creature's encounter, over and over, run `just encounter bigfoot`. It installs the debug build first. `just cryptids` lists the creature ids it takes. It's for checking the creature art and animation. After each round it shows the photos you took, printed as the journal prints them. To see an encounter in one case's own scenery, such as a regional story's copy in one state, pass a case id instead: `adb shell am start -n app.unconfirmed.game/.MainActivity --es debugEncounter tree-stand-al`.
- `just clues` shows the picture for every clue type and trait on one page.
- The animation frames for the creatures that walk, fly or stand come from `tools/cryptid_frames.py`. Change a rig there and run `python3 tools/cryptid_frames.py` to rewrite the drawables and `CreatureFrames.kt`. Add `--preview DIR` to also write SVGs of every frame.
- `just cryptid-catalog` opens a page of every creature in the game, for deciding what to work on next. Each card shows its animation, where it's reported (its own entry or a regional range), its cases, and the lure that draws it in. Above them are the gaps: creatures with no case, no lure or borrowed art, and states with no creature of their own. It's built from the real cases by `CatalogExportTest` and from the drawables the app ships, by `tools/cryptid_catalog.py`.
- On an emulator, set GPS with `adb emu geo fix <lon> <lat>`, and turn the phone with Extended controls → Virtual sensors to pan the scene.
