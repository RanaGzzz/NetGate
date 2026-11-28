# NetGate — Build Toolchain

The repository ships a committed Gradle wrapper — `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` and `gradle/wrapper/gradle-wrapper.properties` — so **`./gradlew` is the intended build and test entry point** and a locally installed Gradle is not required. A JDK and an Android SDK still have to be present; this document records the exact toolchain and every local prerequisite so any machine (or CI) can reproduce a build and a test run.

> **Verification status:** the commands below have *not* been executed in the environment where this document was last corrected (no JDK and no Android SDK were installed there). Nothing here should be read as a claim that the build, the tests or lint currently pass.

## Versions (from the project, do not change casually)

| Component | Version | Source |
| :--- | :--- | :--- |
| Gradle | **9.3.1** | `gradle/wrapper/gradle-wrapper.properties` |
| AGP | 9.1.1 | `gradle/libs.versions.toml` |
| Kotlin | 2.2.10 (Compose plugin same version) | `gradle/libs.versions.toml` |
| KSP | 2.3.5 | `gradle/libs.versions.toml` |
| JDK | **21** | `README.md`, CI workflow |
| compileSdk | 36 (`minorApiLevel = 1`) → SDK platform **android-36.1** | `app/build.gradle.kts` |
| targetSdk / minSdk | 36 / 24 | `app/build.gradle.kts` |
| Build-tools | 36.0.0 (AGP default) or 36.1.0 | installed by AGP |
| Compose BOM | 2025.12.00 | `gradle/libs.versions.toml` |

## One-time local prerequisites

These are **not** committed (they are in `.gitignore`) and must exist on each machine:

```shell
# 1. Local env file for the Secrets Gradle Plugin
test -f .env || cp .env.example .env

# 2. Debug signing key (keep it, so you can update-install over previous builds)
keytool -genkeypair -v -keystore debug.keystore \
  -storepass android -keypass android -alias androiddebugkey \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"

# 3. SDK location (either local.properties or ANDROID_HOME)
echo "sdk.dir=$ANDROID_SDK_ROOT" > local.properties
```

Android SDK packages required:

```shell
sdkmanager "platform-tools" \
           "platforms;android-36.1" \
           "platforms;android-36" \
           "build-tools;36.1.0"
yes | sdkmanager --licenses
```

## Build and test

```shell
# JVM/Robolectric suite: 282 @Test methods across 32 classes in app/src/test
# (plus 6 instrumented tests in app/src/androidTest that need a device)
./gradlew :app:testDebugUnitTest

# Android lint; `lint { abortOnError = true }` in app/build.gradle.kts, so an
# error-severity finding fails this task.
./gradlew :app:lintDebug

# Debug APK. ABI splits are enabled only when GITHUB_ACTIONS=true or a *Release*
# task is requested (see `splits {}` in app/build.gradle.kts), so a local build
# produces the single app-debug.apk while CI produces a universal APK plus one
# APK per architecture.
./gradlew :app:assembleDebug
# local → app/build/outputs/apk/debug/app-debug.apk
# CI    → app/build/outputs/apk/debug/app-universal-debug.apk
#         app/build/outputs/apk/debug/app-<abi>-debug.apk
```

Count results from the JUnit XML rather than from the console summary, because
the summary line is not machine-checkable:

```shell
python3 - <<'PY'
import glob, xml.etree.ElementTree as ET
t = f = e = s = 0
for path in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    root = ET.parse(path).getroot()
    t += int(root.get('tests', 0)); f += int(root.get('failures', 0))
    e += int(root.get('errors', 0)); s += int(root.get('skipped', 0))
print(f"tests={t} passed={t - f - e - s} failures={f} errors={e} skipped={s}")
PY
```

## Device verification

Two checks need a running emulator or device and therefore live in their own workflows:

```shell
# Launch, VPN-consent and Wi-Fi permission smoke tests (workflow: Device smoke tests)
./gradlew :app:connectedDebugAndroidTest

# Cold-start macrobenchmark; compare the metrics table between runs
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
```

## Baseline profile

Release builds ship an ART **Baseline Profile** (and Startup Profile) so the first frames after launch do not wait for JIT warm-up. The setup has three parts:

- `:app` applies the `androidx.baselineprofile` plugin and depends on the producer module via `"baselineProfile"(project(":baselineprofile"))`.
- `:baselineprofile` is a `com.android.test` module that only drives `:app`; it contains no app code.
- `androidx.profileinstaller` is a runtime dependency of `:app`, so the profile is installed on first launch, including API 24–30 and devices without Cloud profiles.

Generate the profile on a connected emulator or device running **API 33+** (or a rooted device):

```shell
# Requires an attached device/emulator; boots the app and records a cold start
./gradlew :app:generateBaselineProfile
```

The task writes the result to
`app/src/release/generated/baselineProfiles/baseline-prof.txt` and
`app/src/release/generated/baselineProfiles/startup-prof.txt`. **Commit those files** — they are
source, not build output. Regenerate them when the startup journey changes materially (new
screens on the launch path, a new startup service, a Compose upgrade).

When you change the generator, edit
`baselineprofile/src/main/java/com/aistudio/netgate/baselineprofile/NetGateBaselineProfileGenerator.kt`.
Only paths that actually run during startup belong in the block marked with
`includeInStartupProfile = true`; anything else makes the startup profile larger without helping launch.

CI can regenerate the profile on demand: run the **Generate Baseline Profile** workflow
(`.github/workflows/baseline-profile.yml`) from the Actions tab, download the `baseline-profile`
artifact and commit the files it contains. The workflow boots an API 34 AOSP emulator and signs the
non-minified release variant with the throwaway debug keystore, so it needs no release secrets.

Because this is a performance change, measure before/after on a physical device (Android Studio's
Startup Profiler, or macrobenchmark with `StartupTimingMetric`) rather than assuming the profile
helped.

## Notes and known environment issues

- **`google-services.json` is absent by design.** The Google Services plugin is configured with `MissingGoogleServicesStrategy.WARN`, so the build prints a warning and continues. Do not add Firebase config unless a feature needs it.
- **Maven Central rate limiting (HTTP 429).** On fresh machines `org.robolectric:nativeruntime-dist-compat:1.0.18` (a ~150 MB jar) can fail with `429 Too Many Requests`. Workaround without touching project files: mirror Maven Central first via an init script.

  ```groovy
  // /tmp/central-mirror.init.gradle
  settingsEvaluated { settings ->
      def repos = settings.dependencyResolutionManagement.repositories
      repos.clear()
      repos.maven { url = uri('https://maven-central.storage-download.googleapis.com/maven2'); name = 'centralMirror' }
      repos.google()
      repos.mavenCentral()
  }
  ```

  ```shell
  ./gradlew :app:testDebugUnitTest -I /tmp/central-mirror.init.gradle
  ```

  To make plain `./gradlew` work everywhere on that machine, install the same script as a user-level init script instead (`~/.gradle/init.d/central-mirror.gradle`). This is machine configuration, not project configuration — nothing is committed and the repository's own repositories stay untouched.

- **Memory.** `gradle.properties` sets `org.gradle.jvmargs=-Xmx4g`. On a small VM (≤3 GB RAM) override per run: `-Dorg.gradle.jvmargs="-Xmx2g -XX:MaxMetaspaceSize=768m"`, optionally with `--no-parallel --no-configuration-cache`.
- **CI runs the full gate, not only a build.** `.github/workflows/build-apk.yml` runs `gradle :app:testDebugUnitTest`, then `gradle :app:lintDebug` (with `abortOnError = true`), and only then `gradle assembleDebug`; on failure it publishes the failing test names as check-run annotations and uploads the test and lint reports. `.github/workflows/instrumentation.yml` runs `:app:connectedDebugAndroidTest` on an API 34 emulator, and `.github/workflows/release-apk.yml` re-runs the unit suite before signing. The workflows call a Gradle installed by `gradle/actions/setup-gradle` and pinned to `9.3.1` in `.github/actions/setup-android/action.yml`; `./gradlew` resolves the same `9.3.1` distribution from `gradle/wrapper/gradle-wrapper.properties`, so the local and CI entry points match. CI also installs Temurin **JDK 21** through that same action.
