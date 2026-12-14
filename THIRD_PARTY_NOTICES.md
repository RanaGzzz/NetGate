# Third-Party Notices

NetGate includes third-party software and assets. This document lists them with
the versions actually resolved for the release build, their licenses, and where to
find the license text and source. It is a technical compliance record, not legal
advice.

Full license texts and source-availability instructions live in
[`docs/licensing/`](docs/licensing/). No root `LICENSE` file is added, and this
document does not choose a license for NetGate's own code.

## How to obtain required source

- **OpenVPN 3 core** (MPL-2.0 route): [`docs/licensing/openvpn3-source/README.md`](docs/licensing/openvpn3-source/README.md)
- **OpenSSL 3.5.1** (Apache-2.0): same page and [`docs/licensing/licenses/Apache-2.0.txt`](docs/licensing/licenses/Apache-2.0.txt)
- **`pie_openvpn` launcher** (GPL-2.0, corresponding source published): [`docs/licensing/gpl-launcher/README.md`](docs/licensing/gpl-launcher/README.md)
- **WireGuard `libwg-quick.so`** (GPL-2.0): [`docs/licensing/wireguard-wg-quick/README.md`](docs/licensing/wireguard-wg-quick/README.md)
- **WireGuard `libwg.so`** (MIT option selected from GPL-2.0 OR MIT): [`docs/licensing/licenses/MIT.txt`](docs/licensing/licenses/MIT.txt), [`docs/licensing/licenses/BSD-2-Clause.txt`](docs/licensing/licenses/BSD-2-Clause.txt)
- **Fonts** (OFL 1.1): [`docs/licensing/fonts/README.md`](docs/licensing/fonts/README.md)
- **Asset attribution**: [`docs/licensing/assets/ATTRIBUTION.md`](docs/licensing/assets/ATTRIBUTION.md)

## Runtime dependencies

Versions are the resolved versions from the release dependency graph, not the
version-catalog declarations.

| Component | Resolved version | Copyright / holder | License | Text / source |
| --- | --- | --- | --- | --- |
| AndroidX Core KTX | 1.18.0 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Activity | 1.10.1 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Biometric | 1.1.0 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Fragment | 1.8.5 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Compose (BOM 2025.12.00) | UI 1.10.0, Material3 1.4.0, icons 1.7.8 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/compose |
| AndroidX Lifecycle | 2.9.4 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Room | 2.7.0 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX DataStore | 1.2.0 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX Work Runtime | 2.10.0 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| AndroidX ProfileInstaller | 1.4.1 | The Android Open Source Project | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin standard library | 2.4.21 | JetBrains s.r.o. | Apache-2.0 | https://github.com/JetBrains/kotlin |
| Kotlin Parcelize runtime | 2.2.21 | JetBrains s.r.o. | Apache-2.0 | https://github.com/JetBrains/kotlin |
| kotlinx.coroutines | 1.10.2 | JetBrains s.r.o. | Apache-2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| kotlinx.serialization | 1.7.3 | JetBrains s.r.o. | Apache-2.0 | https://github.com/Kotlin/kotlinx.serialization |
| OkHttp | 4.12.0 | Square, Inc. | Apache-2.0 | https://square.github.io/okhttp/ |
| OkHttp Public Suffix List data | compiled from publicsuffix.org | Mozilla Foundation / PSL contributors | MPL-2.0 | [`docs/licensing/licenses/Public-Suffix-List-NOTICE.txt`](docs/licensing/licenses/Public-Suffix-List-NOTICE.txt) |
| Okio | 3.9.1 | Square, Inc. | Apache-2.0 | https://github.com/square/okio |
| WireGuard Tunnel | 1.0.20260102 | WireGuard project | Apache-2.0 (POM) | https://www.wireguard.com/ |
| MMKV | 1.3.16 | Tencent / THL A29 Limited | BSD-3-Clause | [`docs/licensing/licenses/MMKV-LICENSE.txt`](docs/licensing/licenses/MMKV-LICENSE.txt) |
| Koin | 4.1.0 | Kotzilla / Koin contributors | Apache-2.0 | https://github.com/InsertKoinIO/koin |
| Stately | 2.1.0 | Touchlab | Apache-2.0 | https://github.com/touchlab/Stately |
| ZXing Core | 3.5.3 | ZXing authors | Apache-2.0 | https://github.com/zxing/zxing |
| Liquid | 1.1.1 | Fletch McKean | Apache-2.0 | https://github.com/fletchmckee/liquid |
| Guava ListenableFuture | 1.0 | Google LLC | Apache-2.0 | https://github.com/google/guava |
| jspecify | 1.0.0 | jspecify contributors | Apache-2.0 | https://github.com/jspecify/jspecify |
| JetBrains annotations | 23.0.0 | JetBrains s.r.o. | Apache-2.0 | https://github.com/JetBrains/java-annotations |

### WireGuard native libraries

The `com.wireguard.android:tunnel:1.0.20260102` artifact declares Apache-2.0 and
bundles `libwg-go.so`, `libwg-quick.so` and `libwg.so`. That declaration covers
the module's Java/Kotlin code only. The native files have separate terms:

| File | Source | Copyright | License |
| --- | --- | --- | --- |
| `libwg-go.so` | `wireguard-go` | WireGuard LLC | MIT |
| `libwg-quick.so` | `wireguard-tools/src/wg-quick/android.c` | Jason A. Donenfeld | GPL-2.0 |
| `libwg.so` | `wireguard-tools/src/*.c` | Jason A. Donenfeld | GPL-2.0 OR MIT, plus BSD-2-Clause `ndk-compat/compat.c` |

`libwg-quick.so` is an executable (PIE, `ET_DYN` with `PT_INTERP`) that is named
`.so` so Android installs it from `lib/`. It comes from the WireGuard for
Android tag `1.0.20260102` (commit `09b75c2b…`) and the `wireguard-tools`
submodule at `e2ecaaa7…`. Its `android.c` source file is GPL-2.0; the
`ndk-compat/compat.c` shim is BSD-2-Clause (WireGuard LLC).

NetGate does not invoke it: it uses `GoBackend`, which loads only
`libwg-go.so`. The file is distributed because it is packaged in the dependency,
so GPL-2.0 applies. The GPL-2.0 text is in
[`docs/licensing/licenses/GPL-2.0.txt`](docs/licensing/licenses/GPL-2.0.txt).
Identification, SHA-256 values and source instructions are in
[`docs/licensing/wireguard-wg-quick/README.md`](docs/licensing/wireguard-wg-quick/README.md).
Corresponding source is published on the v3.11.0 release as
[`netgate-3.11.0-wireguard-wg-quick-gpl-source.zip`](https://github.com/RanaGzzz/NetGate/releases/download/v3.11.0/netgate-3.11.0-wireguard-wg-quick-gpl-source.zip)
(53,331 bytes, SHA-256
`ee9698c4e14a50f09373b03ca97c9f0fc8160fe6b17981a50ea133efcd9c647b`), added on
2026-12-14. The published asset was downloaded again and checked: its size,
digest and bytes match the prepared archive, and its `verify.py` reports
`OK 17 files verified`. Whether this separate asset satisfies the GPL-2.0
section 3 route for the binary already shipped in the APK is a legal question
for the owner; this record does not settle it.

#### `libwg.so`

`libwg.so` is the multi-call `wg` tool. The source is `wireguard-tools` at
commit `e2ecaaa739144997ccff89d6ad6ec81698ea6ced` (version `1.0.20250521`). The
`tunnel` CMake rule builds it from `wireguard-tools/src/*.c` plus
`tunnel/tools/ndk-compat/compat.c`. All 12 compiled `src/*.c` files carry
`SPDX-License-Identifier: GPL-2.0 OR MIT` and
`Copyright (C) 2015-2020 Jason A. Donenfeld`. `compat.c` is BSD-2-Clause,
Copyright (c) 2017-2025 WireGuard LLC.

NetGate selects the **MIT** option for its distribution of `libwg.so`, subject
to legal confirmation. The MIT permission text with the copyright notices is in
[`docs/licensing/licenses/MIT.txt`](docs/licensing/licenses/MIT.txt). The
BSD-2-Clause text for `compat.c` is in
[`docs/licensing/licenses/BSD-2-Clause.txt`](docs/licensing/licenses/BSD-2-Clause.txt).
The MIT route needs the copyright and permission notice, not source
distribution, so it does not impose GPL-2.0 section 3 corresponding-source
duties for this dual-licensed component.

This choice applies to `libwg.so` only. `libwg-quick.so` stays GPL-2.0 and keeps
its own source-offer gap; the MIT option for `libwg.so` does not resolve it.
NetGate does not call `libwg.so` either: `GoBackend` loads only `libwg-go.so`.

## Native components inside `libovpn3.so`

`libovpn3.so` is shipped by `io.github.tim06:vpnprotocols-openvpn:3.0.4`. That AAR
declares Apache-2.0, but the declaration covers only the wrapper's Kotlin/Java
code. The native library contains the following, with separate licenses:

| Component | Version / revision | License | Source |
| --- | --- | --- | --- |
| OpenVPN 3 core | `e43f5fb468633faea6d3e87cebe384118a8aa652` | MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception | https://github.com/OpenVPN/openvpn3 |
| OpenSSL | 3.5.1 (1 Jul 2025) | Apache-2.0 | commit `29343663996ebebf9657fac104c703df8a2da515` |
| Asio | bundled | Boost Software License 1.0 | https://github.com/chriskohlhoff/asio |
| LZ4 | bundled | BSD-2-Clause | https://github.com/lz4/lz4 |

NetGate relies on the **MPL-2.0** route for the OpenVPN 3 core. The OpenSSL
exception text is in
[`docs/licensing/licenses/OpenVPN3-OpenSSL-Exception.txt`](docs/licensing/licenses/OpenVPN3-OpenSSL-Exception.txt);
MPL-2.0 text is in [`docs/licensing/licenses/MPL-2.0.txt`](docs/licensing/licenses/MPL-2.0.txt).

### `pie_openvpn` launcher assets

The wrapper also ships `assets/pie_openvpn.*`, a `minivpn.c` launcher associated
with the GPL-2.0 `ics-openvpn` project ("OpenVPN for Android", Copyright (c)
2012-2022 Arne Schwabe; GPL-2.0 with additional terms). NetGate does **not**
invoke these; it uses the OpenVPN 3 core. Disassembly shows the launchers contain
no OpenVPN code: their only code is the NDK C runtime, and `main` is an undefined
import from `libopenvpn.so`, which is not distributed in the APK.

Corresponding source is published on the v3.11.0 release as
[`netgate-3.11.0-pie-openvpn-gpl-source.zip`](https://github.com/RanaGzzz/NetGate/releases/download/v3.11.0/netgate-3.11.0-pie-openvpn-gpl-source.zip)
(SHA-256 `3c609e88c291ed6694827cfbcca9be2871179644241b3ac3ab7e48185f9d896f`).
It contains the 0-byte `minivpn.c`, the upstream CMake rule at `v0.7.62`, the
ics-openvpn `doc/LICENSE.txt`, the GPL-2.0 text and attribution. Status and the
combined-work caveat are in
[`docs/licensing/gpl-launcher/README.md`](docs/licensing/gpl-launcher/README.md).

## Build-time / desugaring

`com.android.tools:desugar_jdk_libs:2.1.5` and its `configuration` artifact are used
for core-library desugaring. Their contents carry different licenses; do not apply
one license to the whole artifact.

| Part | License | Text |
| --- | --- | --- |
| `desugar_jdk_libs` (OpenJDK-derived code) | GPL-2.0 with GNU Classpath Exception | [`docs/licensing/licenses/GPL-2.0.txt`](docs/licensing/licenses/GPL-2.0.txt), [`Classpath-Exception.txt`](docs/licensing/licenses/Classpath-Exception.txt) |
| OpenJDK additional terms | GPL-2.0 with Classpath Exception; OpenJDK Assembly Exception | [`Assembly-Exception.txt`](docs/licensing/licenses/Assembly-Exception.txt), [`ADDITIONAL_LICENSE_INFO.txt`](docs/licensing/licenses/ADDITIONAL_LICENSE_INFO.txt) |
| `desugar_jdk_libs_configuration` (R8-derived) | BSD-3-Clause (R8 project) | [`docs/licensing/licenses/R8-BSD-3-Clause.txt`](docs/licensing/licenses/R8-BSD-3-Clause.txt) |
| Google-added files | Apache-2.0 | [`docs/licensing/licenses/Apache-2.0.txt`](docs/licensing/licenses/Apache-2.0.txt) |

## Bundled fonts

| Font | Version | License | Text |
| --- | --- | --- | --- |
| Space Grotesk | 2.000 | SIL OFL 1.1 | [`docs/licensing/licenses/OFL-1.1.txt`](docs/licensing/licenses/OFL-1.1.txt) |
| Plus Jakarta Sans | 2.071 | SIL OFL 1.1 | [`docs/licensing/licenses/OFL-1.1.txt`](docs/licensing/licenses/OFL-1.1.txt) |

Copyright notices and subsetting notes are in
[`docs/licensing/fonts/README.md`](docs/licensing/fonts/README.md).

## Assets

- The shield glyph in `docs/assets/netgate-icon.svg` is from Google Material Design
  Icons, Apache-2.0.
- Three launcher JPEGs carry C2PA "Created by Google Generative AI" metadata.
- See [`docs/licensing/assets/ATTRIBUTION.md`](docs/licensing/assets/ATTRIBUTION.md).

## Build and test tools (not shipped in the release APK)

- Gradle, Android Gradle Plugin 9.1.1, KSP 2.3.12, Kotlin 2.4.21: Apache-2.0 /
  respective upstream licenses.
- Robolectric 4.16.1: MIT.
- JUnit 4.13.2: EPL-1.0.
- AndroidX Test (core 1.6.1, runner 1.6.2), Espresso 3.7.0: Apache-2.0.
- AndroidX Baseline Profile 1.5.0, benchmark-macro-junit4 1.5.0, uiautomator 2.3.0: Apache-2.0.

## Unresolved items

- **`pie_openvpn` launcher**: a corresponding-source bundle is published and the
  narrow reading is documented. A stricter combined-work reading (which would also
  need the exact `schwabe/openvpn` revision) is not resolved. See the GPL launcher page.
- **OpenVPN 3 exact build**: the identified upstream commit is the best available
  correspondence; bit-for-bit reproducibility from that commit is not proved, and the
  original wrapper build project is deleted.
- **WireGuard `libwg-quick.so` corresponding source**: license and upstream
  revision are established, and the source ZIP (53,331 bytes, SHA-256
  `ee9698c4…`) is published as an additional asset on v3.11.0 since 2026-12-14.
  Whether that separate asset satisfies the GPL-2.0 section 3 route for the
  binary already distributed in the APK still needs legal confirmation. This
  applies to `libwg-quick.so` only.
- **WireGuard `libwg.so` license election**: the MIT option is selected in this
  record, but it needs legal confirmation. The option is also untested against
  the AAR's Apache-2.0 declaration, which does not cover the native files.
  Whether the combined app distribution is acceptable is a legal question.
- **PNG launcher icons and README screenshots**: no embedded provenance metadata;
  capture/generation method not established.
- **NetGate project license**: not decided. No root `LICENSE` file is present.

## Project license

Pending owner confirmation, no project-wide license is chosen here. This file does
not claim that any part of NetGate's own code is MIT, Apache-2.0, or any other
license.
