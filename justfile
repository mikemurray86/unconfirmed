# Android Studio's bundled JDK, because Gradle can't run on the system's Java 27.
export JAVA_HOME := env_var_or_default("JAVA_HOME", "/opt/android-studio/jbr")

# List the available recipes
default:
    @just --list

# Build the debug APK
build:
    ./gradlew :app:assembleDebug

# Build the signed release bundle (.aab) for Google Play. Needs keystore.properties, see README.md
bundle:
    @test -f keystore.properties || (echo "keystore.properties is missing, see README.md" && exit 1)
    @test -n "${GAME_CONTACT:-}" || (echo "GAME_CONTACT is not set, so the release would have no weather or cryptid requests. See README.md" && exit 1)
    ./gradlew :app:bundleRelease
    @echo "Bundle: app/build/outputs/bundle/release/"

# Print the newest CHANGELOG.md entry as Play Console release notes. Stops if it isn't for this versionName, is empty or is too long
release-notes:
    #!/usr/bin/env bash
    set -euo pipefail
    version=$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
    heading=$(grep -m1 '^## ' CHANGELOG.md | sed 's/^## *//')
    if [ "$heading" != "$version" ]; then
        echo "CHANGELOG.md's newest entry is $heading, but versionName is $version" >&2
        exit 1
    fi
    notes=$(awk '/^## /{n++; next} n==1' CHANGELOG.md | sed '/./,$!d' | sed -e :a -e '/^\n*$/{$d;N;ba' -e '}')
    length=${#notes}
    if [ "$length" -eq 0 ]; then
        echo "CHANGELOG.md's $version entry is empty" >&2
        exit 1
    fi
    if [ "$length" -gt 500 ]; then
        echo "The $version notes are $length characters, and the Play Console takes 500" >&2
        exit 1
    fi
    printf '<en-US>\n%s\n</en-US>\n' "$notes"
    echo "($length of 500 characters)" >&2

# Build the bundle and upload it to a Google Play track with the CHANGELOG.md notes, for example: just publish-play, or just publish-play production. Add draft to roll it out by hand. See README.md
publish-play track="internal" draft="":
    #!/usr/bin/env bash
    set -euo pipefail
    case "{{draft}}" in ""|draft) ;; *) echo "The second argument can only be draft" >&2; exit 1 ;; esac
    credentials="${PLAY_CREDENTIALS:-play-service-account.json}"
    test -f "$credentials" || { echo "$credentials is missing, see README.md" >&2; exit 1; }
    notes=$(just release-notes | sed '1d;$d')
    just bundle
    version=$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
    tools/publish_play.py \
        --package app.unconfirmed.game \
        --bundle app/build/outputs/bundle/release/unconfirmed-release.aab \
        --mapping app/build/outputs/mapping/release/mapping.txt \
        --credentials "$credentials" \
        --track {{track}} \
        --version-name "$version" \
        --notes "$notes" \
        {{ if draft == "draft" { "--draft" } else { "" } }}

# Download the APK Google Play signed for this versionCode, once it's uploaded. The GitHub release uses it
play-apk output="app/build/outputs/play/unconfirmed-play.apk":
    #!/usr/bin/env bash
    set -euo pipefail
    tools/download_play_apk.py \
        --package app.unconfirmed.game \
        --version-code "$(sed -n 's/^ *versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)" \
        --credentials "${PLAY_CREDENTIALS:-play-service-account.json}" \
        --output "{{output}}"

# Build the signed APK and upload it to the Amazon Appstore with the CHANGELOG.md notes. Add submit to send it to review, otherwise press Submit in the console. See README.md
publish-amazon submit="":
    #!/usr/bin/env bash
    set -euo pipefail
    case "{{submit}}" in ""|submit) ;; *) echo "The argument can only be submit" >&2; exit 1 ;; esac
    for name in AMAZON_APP_ID AMAZON_CLIENT_ID AMAZON_CLIENT_SECRET; do
        test -n "${!name:-}" || { echo "$name is not set, see README.md" >&2; exit 1; }
    done
    notes=$(just release-notes | sed '1d;$d')
    test -f keystore.properties || { echo "keystore.properties is missing, see README.md" >&2; exit 1; }
    test -n "${GAME_CONTACT:-}" || { echo "GAME_CONTACT is not set, so the release would have no weather or cryptid requests. See README.md" >&2; exit 1; }
    ./gradlew :app:assembleRelease
    tools/publish_amazon.py \
        --app-id "$AMAZON_APP_ID" \
        --apk app/build/outputs/apk/release/unconfirmed-release.apk \
        --notes "$notes" \
        {{ if submit == "submit" { "--submit" } else { "" } }}

# Upload the release to both stores: Play's internal track, and an Amazon edit left for you to submit
publish: publish-play publish-amazon

# Make the upload key for Google Play. Run once and back the file up somewhere safe
keystore:
    @test ! -f upload-key.jks || (echo "upload-key.jks already exists" && exit 1)
    $JAVA_HOME/bin/keytool -genkeypair -v -keystore upload-key.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000

# Run the unit tests
test:
    ./gradlew :shared:test :app:testDebugUnitTest

# Run ktlint and Android Lint
lint:
    ./gradlew ktlintCheck :app:lintDebug

# Fix the Kotlin style problems ktlint can fix by itself
format:
    ./gradlew ktlintFormat

# Run the linters and tests, then build the APK
check: lint test build

# Install the debug build on a connected phone or emulator
install:
    ./gradlew :app:installDebug

# Install the signed release build on a connected phone or emulator. Needs keystore.properties, see README.md
install-release:
    @test -f keystore.properties || (echo "keystore.properties is missing, see README.md" && exit 1)
    @test -n "${GAME_CONTACT:-}" || (echo "GAME_CONTACT is not set, so the build would have no weather or cryptid requests. See README.md" && exit 1)
    ./gradlew :app:installRelease

# Uninstall the game and install the debug build, for when a release build is in the way. Wipes its saved data
reinstall:
    -adb uninstall app.unconfirmed.game
    ./gradlew :app:installDebug

# List the cryptids that have encounter art, by the id `just encounter` takes
cryptids:
    @sed -n '/^fun creatureFrames/,/^}/s/^ *"\([a-z-]*\)" ->.*/\1/p' app/src/main/kotlin/app/unconfirmed/game/ui/EncounterScreen.kt

# Open a creature's review page: its animation from its rig in tools/cryptid_frames.py, then its field-guide entry, lore, lures and every case it answers, with the evidence (the words and the picture the app draws for each clue) and which suspects each hand of clues leaves. Takes a rig or a creature id, for example: just preview specter_moose. Leave out the name to list them
preview name="":
    @if [ -n "{{name}}" ]; then ./gradlew :shared:test --tests '*CatalogExportTest*' :app:testDebugUnitTest -PclueArt --rerun -q && python3 -B tools/creature_page.py "{{name}}" --open; else python3 -B tools/creature_page.py; fi

# List the cryptid research in research/cryptids/ by status, and check it against the game. Give a status to list only those, for example: just cryptid-ideas candidate
cryptid-ideas status="":
    @python3 -B tools/cryptid_research.py {{status}}

# Open a web page of every cryptid in the game: its art, where it's reported, its cases and the bait that draws it in or puts it off
cryptid-catalog:
    ./gradlew :shared:test --tests '*CatalogExportTest*' --rerun -q
    @python3 tools/cryptid_catalog.py --open

# Rebuild the website's Cryptipedia from the game's creatures and the research on candidates: its pages, pictures and sitemap, all in docs/
cryptipedia:
    ./gradlew :shared:test --tests '*CatalogExportTest*' --rerun -q
    @python3 -B tools/cryptipedia.py

# Make the game's smaller copies of the sketches in docs/img/sketches/, after adding or changing one
sketches:
    @python3 -B tools/cryptid_sketches.py

# Uninstall the game and install the signed release build, for when a debug build is in the way. Wipes its saved data
reinstall-release:
    @test -f keystore.properties || (echo "keystore.properties is missing, see README.md" && exit 1)
    @test -n "${GAME_CONTACT:-}" || (echo "GAME_CONTACT is not set, so the build would have no weather or cryptid requests. See README.md" && exit 1)
    -adb uninstall app.unconfirmed.game
    ./gradlew :app:installRelease

# Install the debug build and go straight to a cryptid's encounter, over and over. See `just cryptids`
encounter id: install
    @just cryptids | grep -qx '{{id}}' || (echo "No cryptid called '{{id}}'. Known cryptids:" && just cryptids && exit 1)
    adb shell am force-stop app.unconfirmed.game
    adb shell am start -n app.unconfirmed.game/.MainActivity --es debugEncounter {{id}}

# Install the debug build and show every clue's picture on one page, for checking the art
clues: install
    adb shell am force-stop app.unconfirmed.game
    adb shell am start -n app.unconfirmed.game/.MainActivity --ez debugClues true

# Render a minute of the game's music to listen to: calm, a clue cue, an encounter, another cue
soundscape:
    ./gradlew :shared:test --tests '*SoundscapeTest*' --rerun -q
    @echo "Preview: shared/build/soundscape-preview.wav"

# Start the Android emulator, for example: just emulator, or just emulator Pixel_9
emulator avd="Medium_Phone_API_36.1":
    ~/Android/Sdk/emulator/emulator -avd {{avd}} &

# Start a Fire tablet stand-in: an AOSP tablet with no Google services and no geocoder, like Amazon's review devices
fire:
    ~/Android/Sdk/emulator/emulator -avd Fire_Like_No_Google -no-snapshot-save &

# Set the emulator's GPS position, for example: just gps 47.608 -122.335. Skip it to test with no GPS
gps lat lon:
    adb shell appops set com.android.shell android:mock_location allow
    -adb shell cmd location providers add-test-provider gps 2>/dev/null
    adb shell cmd location providers set-test-provider-enabled gps true
    adb shell cmd location providers set-test-provider-location gps --location {{lat}},{{lon}} --accuracy 5

# Undo `just gps`: remove the stand-in GPS so the emulator's own, and its location panel, work again
gps-off:
    -adb shell cmd location providers remove-test-provider gps

# Delete build output
clean:
    ./gradlew clean
