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

# Print the newest CHANGELOG.md entry as Play Console release notes. Stops if it isn't for this versionName or is too long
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
    if [ "$length" -gt 500 ]; then
        echo "The $version notes are $length characters, and the Play Console takes 500" >&2
        exit 1
    fi
    printf '<en-US>\n%s\n</en-US>\n' "$notes"
    echo "($length of 500 characters)" >&2

# Make the upload key for Google Play. Run once and back the file up somewhere safe
keystore:
    @test ! -f upload-key.jks || (echo "upload-key.jks already exists" && exit 1)
    $JAVA_HOME/bin/keytool -genkeypair -v -keystore upload-key.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000

# Run the unit tests
test:
    ./gradlew :shared:test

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

# Delete build output
clean:
    ./gradlew clean
