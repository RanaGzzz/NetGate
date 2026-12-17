# Contributing to NetGate

Thank you for helping improve **NetGate**! Whether you are reporting a bug, suggesting a feature, or submitting a pull request, your contributions are appreciated.

---

## 🐛 Reporting Bugs & Requesting Features

Before opening a new issue, please check [existing issues](https://github.com) to avoid duplicates.

- **Bug Reports:** Use the **Bug Report** template and include your NetGate version, Android version, device model, and steps to reproduce.
- **Feature Requests:** Use the **Feature Request** template and describe the problem your idea solves.

> [!IMPORTANT]
> When sharing logs or diagnostic exports, make sure personal IP addresses, private DNS endpoints, or WireGuard keys are redacted.

---

## 🛠️ Local Development Setup

### Prerequisites
- **JDK 21**
- **Android Studio** (Ladybug or newer) or **Android SDK** (`API 36.1`, Build-Tools `36.0.0`)
- `local.properties` pointing to your Android SDK (`sdk.dir=/path/to/sdk`)

### Clone & Build
1. Fork the repository and clone your fork:
   ```bash
   git clone https://github.com<your-username>/NetGate.git
   cd NetGate
   ```
2. Build the debug APK and run unit tests:
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```

---

## 🚀 Submitting a Pull Request

1. **Create a branch** from `main` for your change:
   ```bash
   git checkout -b fix/short-description
   ```
2. **Keep changes focused:** Follow the existing Kotlin, Jetpack Compose, and MVVM conventions used across the codebase.
3. **Verify your build:** Ensure `:app:assembleDebug` and `:app:testDebugUnitTest` pass without new warnings or errors.
4. **Open a Pull Request:** Describe what changed, why it is needed, and attach screenshots or screen recordings for any UI updates.
