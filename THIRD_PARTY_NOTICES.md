# Third-Party Notices

This document lists third-party software and assets used by NetGate. It is a technical audit, not legal advice.

## Source code ownership

No copyright or license headers were found in the NetGate source files. The repository is published under the GitHub account `RanaGzzz`. Before a project license is added, the repository owner must confirm ownership and contributor permissions.

## Runtime dependencies

| Dependency | Version | License | Source |
| --- | --- | --- | --- |
| AndroidX Core KTX | 1.18.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Activity Compose | 1.10.1 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Biometric | 1.1.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Fragment KTX | 1.8.5 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Compose BOM | 2025.12.00 | Apache-2.0 | https://developer.android.com/jetpack/compose |
| AndroidX Lifecycle | 2.8.7 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Room | 2.7.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX DataStore Preferences | 1.1.7 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Work Runtime KTX | 2.10.0 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX ProfileInstaller | 1.4.1 | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin Coroutines | 1.10.2 | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| OkHttp | 4.12.0 | Apache-2.0 | https://square.github.io/okhttp/ |
| WireGuard Tunnel | 1.0.20260102 | MIT | https://www.wireguard.com/ |
| OpenVPN (vpnprotocols-openvpn) | 3.0.4 | See upstream | https://github.com/schwabe/ics-openvpn |
| Liquid (fletchmckee.liquid) | 1.1.1 | See upstream | https://github.com/fletchmckee/liquid |
| ZXing Core | 3.5.3 | Apache-2.0 | https://github.com/zxing/zxing |
| Desugar JDK Libs | 2.1.5 | Apache-2.0 / GPL (with Classpath Exception) | https://developer.android.com/studio/write/java8-support |

## Build and test tools

These tools are used for development and are not shipped in the release APK.

- Gradle, AGP, KSP, Kotlin Compose plugin: Apache-2.0 / respective upstream licenses.
- Robolectric: MIT / Apache-2.0.
- JUnit: EPL-1.0.
- AndroidX Test, Espresso: Apache-2.0.

## Assets

- App icon and screenshots in `docs/screenshots/` and `docs/assets/` are repository assets. Their origin and license terms should be confirmed by the repository owner.
- No separate font license file was found in the repository.

## Unresolved items

- The exact license text for `liquid` and `vpnprotocols-openvpn` should be verified from their official repositories before redistribution claims are made.
- No original copyright holder or year is recorded in the repository.

## Recommended project license

Pending owner confirmation, either MIT or Apache-2.0 is a reasonable choice. Apache-2.0 provides an explicit patent grant and matches most AndroidX dependencies. MIT is shorter and simpler. Because source ownership and contributor permissions are not documented in the repository, no `LICENSE` file is added by this cleanup.
