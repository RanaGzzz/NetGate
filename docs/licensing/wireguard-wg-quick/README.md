# WireGuard `libwg-quick.so` — GPL-2.0 Provenance

This page records the identification, provenance and license status of the
`libwg-quick.so` files in the published NetGate 3.11.0 APK. It is a technical
compliance record, not legal advice.

## 1. Binary identification

Release APK: `netgate-3.11.0.apk`, 55,076,112 bytes, SHA-256
`ddd003d0dce4ba69ed8003040b424189495438715f7618d68d1ede6741eae839`.

| APK path | ABI | Size (bytes) | SHA-256 |
| --- | --- | --- | --- |
| `lib/arm64-v8a/libwg-quick.so` | AArch64 | 29,952 | `a032456fbd3b8e577f6b4026ae049c4e7c9056cb7511f77c059e059394cb9092` |
| `lib/armeabi-v7a/libwg-quick.so` | ARMv7 | 22,736 | `59277d78315487b5b53d2569131427d1ce9178a5e01f9655d6664cf224242a7a` |
| `lib/x86/libwg-quick.so` | x86 | 31,820 | `360c91cc6e0483598865ba8414f99fddd712f2917a49599b326a20a4e6600700` |
| `lib/x86_64/libwg-quick.so` | x86-64 | 31,504 | `980dcb7125ba08787643a466daaf862113f7338e679bf336da2515fefea85ccd` |

The four files are byte-identical to the `jni/<abi>/libwg-quick.so` entries in
`com.wireguard.android:tunnel:1.0.20260102` (AAR SHA-256
`2b9c16db026496123e4db695d26d03d1958a201096c7c4c89b21077dc70f3119`).

Format:

- ELF little-endian, `ET_DYN` (position-independent), entry point set, and an
  `PT_INTERP` of `/system/bin/linker64` or `/system/bin/linker`.
- These are **executables**, not loadable libraries, even though the file name
  ends in `.so`. The `.so` name is used so that Android installs the file from
  `lib/` and keeps it executable.
- `.text` sizes are about 12–14 KB per ABI. `.comment` reports
  `Android (12027248, ...) clang version 18.0.1`, `Linker: LLD 18.0.1`, and the
  `.note.android.ident` build number `12077973` (Android NDK r27).
- No `.note.gnu.build-id` is present; the upstream build passes
  `-Wl,--build-id=none`.
- Embedded strings show the Android variant of `wg-quick`: `IncludedApplications=`,
  `ExcludedApplications=`, `android.net.IDnsResolver`, `libbinder_ndk.so`,
  `/data/system/packages.list`, `wg setconf `, `ip link add %s type wireguard`,
  `am broadcast -a com.wireguard.android.action.REFRESH_TUNNEL_STATES
  com.wireguard.android`, and the `Usage: %s [ up | down ] ...` text.
- The embedded package name is `com.wireguard.android`, which matches the
  upstream `release` build argument `-DANDROID_PACKAGE_NAME=com.wireguard.android`.

## 2. Provenance

The binary is built by the `tunnel` module of the WireGuard for Android project,
not by NetGate and not by the `tim06` wrapper.

| Item | Value |
| --- | --- |
| Upstream repository | https://git.zx2c4.com/wireguard-android |
| Release tag | `1.0.20260102` |
| Commit | `09b75c2bd37f749e2a8c85876394854113c74be7` (2026-01-02) |
| Build file | `tunnel/tools/CMakeLists.txt` at that commit |
| Source file | `wireguard-tools/src/wg-quick/android.c`, 38,424 bytes (LF), SHA-256 `744c380b89039d412294e7dbdf6c843c66cfdf96ad28db909424a8b8b514bc7d`, blob `1263ee416ada9d5dc1fe7e5dcf97b82300ed4c4d` |
| `wireguard-tools` submodule commit | `e2ecaaa739144997ccff89d6ad6ec81698ea6ced` (2025-05-21) |
| Compatibility shim | `tunnel/tools/ndk-compat/compat.c` |
| ELF post-processing | `termux-elf-cleaner` at `7efc05090675ec6161b7def862728086a26c3b1f` |

The build rule is:

```cmake
add_executable(libwg-quick.so wireguard-tools/src/wg-quick/android.c ndk-compat/compat.c)
target_compile_options(libwg-quick.so PUBLIC -std=gnu11 -include ${CMAKE_CURRENT_SOURCE_DIR}/ndk-compat/compat.h -DWG_PACKAGE_NAME=\"${ANDROID_PACKAGE_NAME}\")
target_link_libraries(libwg-quick.so -ldl)
```

This is the same `wg-quick` program that exists as a shell script on Linux,
rewritten in C for Android by the WireGuard project. It is not the
`linux.bash` script, and it is not the `tim06/VPNProtocols` launcher code.

### Evidence that the binary matches this source

- Every functional string in the binary is present in `android.c` or
  `compat.c`. The only differences are compiler/runtime symbols, strings built
  from macros at compile time (`WG_CONFIG_SEARCH_PATHS`, `am broadcast -a ...
  <package>`), and command templates assembled with `asprintf`/`snprintf`.
- The embedded default config search path
  `/data/misc/wireguard /data/data/com.wireguard.android/files` is the expansion
  of `WG_CONFIG_SEARCH_PATHS` with `WG_PACKAGE_NAME="com.wireguard.android"`,
  which is the upstream `release` variant argument.
- The Binder/DNS code path (`android.net.IDnsResolver`, `libbinder_ndk.so`) exists
  only in the Android `android.c` source, not in the shell script.
- A bit-for-bit rebuild was **not** attempted, because NDK r27 and the upstream
  Gradle build were not run here. Byte identity with an upstream build is
  therefore not proved.

`libwg-quick.so` is unmodified by NetGate: the APK contains the AAR entry
unchanged, and NetGate does not repackage, patch or re-sign native libraries.

## 3. License

`wireguard-tools/src/wg-quick/android.c` carries:

```
// SPDX-License-Identifier: GPL-2.0
/*
 * Copyright (C) 2015-2021 Jason A. Donenfeld <Jason@zx2c4.com>. All Rights Reserved.
 */
```

The GPL-2.0 text is in [`../licenses/GPL-2.0.txt`](../licenses/GPL-2.0.txt)
(SHA-256 `edaef632cbb643e4e7a221717a6c441a4c1a7c918e6e4d56debc3d8739b233f6`).
The `wireguard-tools` `COPYING` file is the GPL-2.0 text
(SHA-256 `189b1af95d661151e054cea10c91b3d754e4de4d3fecfb074c1fb29476f7167b`).
`ndk-compat/compat.c` is BSD-2-Clause, Copyright © 2017-2025 WireGuard LLC,
which is compatible with GPL-2.0.

The resulting `libwg-quick.so` is therefore distributed under **GPL-2.0**, not
Apache-2.0.

### The Apache-2.0 declaration does not cover this file

The AAR POM and `tunnel/build.gradle.kts` declare "The Apache Software License,
Version 2.0". The root `COPYING` of `wireguard-android` is also Apache-2.0. That
declaration covers the Java/Kotlin code of the `tunnel` module. It does not
cover `libwg-quick.so`, whose source file is GPL-2.0. The published
`tunnel-1.0.20260102-sources.jar` contains Java sources only: it has no `.c`
files and no license or notice file.

The other two native files have different terms and must not be merged with
the GPL-2.0 position above:

- `libwg.so` is built from `wireguard-tools/src/*.c` (all
  `GPL-2.0 OR MIT`) plus the BSD-2-Clause `ndk-compat/compat.c`. NetGate selects
  the MIT option for it. This does not change the `libwg-quick.so` position.
- `libwg-go.so` is a separate `wireguard-go` build (MIT).

See [`../../../THIRD_PARTY_NOTICES.md`](../../../THIRD_PARTY_NOTICES.md) for the
MIT and BSD-2-Clause notices.

## 4. Obligations (GPL-2.0)

For each distributed copy of `libwg-quick.so`:

1. **License text** — include the full GPL-2.0 text. Done: the repository
   carries it at [`../licenses/GPL-2.0.txt`](../licenses/GPL-2.0.txt).
2. **Copyright notice** — keep the Jason A. Donenfeld notice and the WireGuard
   LLC BSD notice for `compat.c`. Done in this page and in
   [`../../../THIRD_PARTY_NOTICES.md`](../../../THIRD_PARTY_NOTICES.md).
3. **Corresponding source** — GPL-2.0 section 3 requires that recipients can get
   the complete corresponding source of the exact binary. The source is the
   upstream commit pair above plus the build files. The corresponding-source ZIP
   is published on the v3.11.0 release (section 6), so the source is publicly
   available and its download is verified. Whether that separate asset satisfies
   the applicable section 3 distribution route for the binary already shipped in
   the APK needs legal confirmation; this record does not declare the duty
   closed. See "Remaining gap".
4. **Modification notices** — none required, because the binary is an unmodified
   upstream build. This is inferred from the AAR byte match, not from a rebuild.
5. **No extra restrictions** — do not apply the AAR's Apache-2.0 terms to this
   GPL-2.0 binary. GPL-2.0 and Apache-2.0 are not compatible in one combined
   work, so the `tunnel` AAR cannot be relied on as a single Apache-2.0 work.

## 5. How to obtain the corresponding source

```sh
git clone https://git.zx2c4.com/wireguard-android
cd wireguard-android
git checkout 09b75c2bd37f749e2a8c85876394854113c74be7   # tag 1.0.20260102
git submodule update --init tunnel/tools/wireguard-tools tunnel/tools/elf-cleaner
# build files and source:
#   tunnel/tools/CMakeLists.txt
#   tunnel/tools/ndk-compat/compat.c, compat.h
#   tunnel/tools/wireguard-tools/src/wg-quick/android.c
```

Build: run the Android NDK CMake build of target `libwg-quick.so` with
`-DANDROID_PACKAGE_NAME=com.wireguard.android`, then `elf-cleaner` as the
post-build step in `CMakeLists.txt`. Only `elf-cleaner` in the same tree is
needed.

## 6. Published corresponding-source archive

A corresponding source archive is published as an additional asset on the
existing v3.11.0 release. Adding it did not change the release tag, the APK or
the OTA manifest.

| Item | Value |
| --- | --- |
| Filename | `netgate-3.11.0-wireguard-wg-quick-gpl-source.zip` |
| Release | [v3.11.0](https://github.com/RanaGzzz/NetGate/releases/tag/v3.11.0) |
| Published | 2026-12-14 |
| Download | https://github.com/RanaGzzz/NetGate/releases/download/v3.11.0/netgate-3.11.0-wireguard-wg-quick-gpl-source.zip |
| Size | 53,331 bytes |
| SHA-256 | `ee9698c4e14a50f09373b03ca97c9f0fc8160fe6b17981a50ea133efcd9c647b` |

The published asset was downloaded again and checked. Its size and SHA-256
match the prepared archive, the bytes are identical, the ZIP test passes, and
the included `verify.py` reports `OK 17 files verified`. The release then held
15 assets: only this ZIP was added, and the other assets were unchanged.

It contains 17 files: the NetGate README, attribution, build instructions,
`verify.py` and build helper; the GPL-2.0 and BSD-2-Clause texts; and 10 files
copied byte-for-byte from the pinned commits above with LF line endings
(`tunnel/tools/CMakeLists.txt`, `ndk-compat/compat.c` and `compat.h`,
`wireguard-tools/src/wg-quick/android.c`, and the six `elf-cleaner` files). Each
upstream file is listed in the archive README with its Git blob id and SHA-256:
for `android.c`, blob `1263ee41…`, 38,424 bytes, SHA-256 `744c380b…`.

Publication and download integrity are verified. Whether this separate asset
satisfies the applicable GPL-2.0 section 3 distribution route for the binary
that was already distributed in the APK remains subject to legal confirmation.
The archive does not claim to be a qualifying written offer, and this page does
not declare the section 3 duty resolved.

## 7. NetGate runtime use

NetGate does **not** invoke `libwg-quick.so`. It uses
`com.wireguard.android.backend.GoBackend`, which loads only `libwg-go.so`
through `SharedLibraryLoader`. `WgQuickBackend`, the class that uses
`wg-quick`, needs root and the tools installer, and NetGate never creates it.
The file is present only because it is packaged in the transitive dependency
`com.wireguard.android:tunnel`. It is still distributed, so the license terms
above apply.

## 8. Remaining gap and owner decisions

- **Formal source offer.** The source ZIP is now publicly downloadable on the
  v3.11.0 release (section 6), and that download is verified. Whether a separate
  release asset meets the GPL-2.0 section 3 route for the binary already in the
  APK, and whether any dated written offer is also needed, are legal questions
  for the owner. Legal advice should confirm the position before this record
  claims the duty is closed.
- **Not rebuilt.** Byte identity with the upstream build is not proved. The
  match rests on strings, build arguments, ABI set and the AAR byte comparison.
- **License incompatibility.** The AAR mixes Apache-2.0 Java code with GPL-2.0
  native code. NetGate links this AAR into its app. The owner should get legal
  advice on whether a distribution of the combined app under a non-GPL license
  is acceptable, and should not treat the AAR as Apache-2.0 only.
- **`libwg.so`** is `GPL-2.0 OR MIT` plus BSD-2-Clause `compat.c`. NetGate
  selects MIT for it, so it has no GPL-2.0 section 3 duty here. That election is
  separate and does not resolve the gap above for `libwg-quick.so`.
