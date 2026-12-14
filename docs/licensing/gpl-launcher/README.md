# `pie_openvpn` Launcher — GPL-2.0 Corresponding Source

This page records the status of the `pie_openvpn.*` executables that are packaged
as assets in the published NetGate 3.11.0 APK, and it identifies the published
corresponding-source bundle.

## Published corresponding-source bundle

- Asset: `netgate-3.11.0-pie-openvpn-gpl-source.zip`
- Release: https://github.com/RanaGzzz/NetGate/releases/tag/v3.11.0
- Download: https://github.com/RanaGzzz/NetGate/releases/download/v3.11.0/netgate-3.11.0-pie-openvpn-gpl-source.zip
- Size: 15,269 bytes
- SHA-256: `3c609e88c291ed6694827cfbcca9be2871179644241b3ac3ab7e48185f9d896f`

The bundle contains the 0-byte `minivpn.c` at its original path, the upstream
`CMakeLists.txt` build rule at tag `v0.7.62`, the ics-openvpn `doc/LICENSE.txt`
with its additional terms, the official GPL-2.0 text, an attribution file, and a
README.

## What the files are

- Files in the APK: `assets/pie_openvpn.arm64-v8a`, `.armeabi-v7a`, `.x86`, `.x86_64`
- Format: small position-independent ELF (ET_DYN) executables (about 4–5 KB),
  built with Android NDK r28 (clang/LLD 19.0.0).
- Origin: the `minivpn.c` launcher from the GPL-2.0 `ics-openvpn`
  ("OpenVPN for Android") project. They arrive through the dependency
  `io.github.tim06:vpnprotocols-openvpn:3.0.4`, which packages them as assets.

## Exact source finding (Phase 2)

Disassembly of the four published files shows that they contain **no OpenVPN
code**:

- The only defined functions and objects are Android C-runtime internals from the
  NDK (`_start`, `_start_main`, `call_fini_array`, `atexit`,
  `__atexit_handler_wrapper`, `__dso_handle`); `.text` is 208–256 bytes.
- `main` is an undefined dynamic symbol (`STB_GLOBAL STT_FUNC SHN_UNDEF`, size 0).
  It is resolved at load time from `libopenvpn.so`.
- `NEEDED` lists `libopenvpn.so`, `libm.so`, `libdl.so`, `libc.so`.

Upstream `main/src/main/cpp/minivpn/minivpn.c` is exactly 0 bytes in every
checked tag (`v0.7.55` through `v0.7.69`). A 0-byte translation unit contributes
no code, which matches the binaries: the `minivpn.c` file symbol is present but
there is no defined `main`. The upstream CMake rule builds the launcher from that
empty file and links it to the `openvpn` shared library:

```cmake
add_executable(pie_openvpn.${ANDROID_ABI} minivpn/minivpn.c)
target_compile_options(pie_openvpn.${ANDROID_ABI} PRIVATE -fPIE)
target_link_libraries(pie_openvpn.${ANDROID_ABI} PRIVATE openvpn -fPIE -pie)
```

## Why `libopenvpn.so` is not in the APK

The published APK contains no `libopenvpn.so` for any ABI. It ships
`libandroidx.graphics.path.so`, `libdatastore_shared_counter.so`, `libmmkv.so`,
`libovpn3.so`, `libwg-go.so`, `libwg-quick.so` and `libwg.so`. NetGate uses the
OpenVPN 3 core (`libovpn3.so`) through
`net.openvpn.ovpn3.ClientAPI_OpenVPNClient`; it does not invoke the OpenVPN 2.x
launcher. Because the required `libopenvpn.so` is absent, the launchers are
non-functional in the APK.

## License position (narrow reading)

Under the narrow reading, the shipped launcher contains no GPL-2.0 expression, so
its complete corresponding source is the 0-byte `minivpn.c` plus the CMake rule.
The GPL-2.0 OpenVPN 2.x library (`libopenvpn.so`) is not distributed, so its
source is not required for this artifact. The published bundle follows this
route.

## Remaining uncertainty: combined-work interpretation

A stricter "combined work" reading could treat the launcher and the
`libopenvpn.so` it links against as one work. Under that reading, the
corresponding source would also include the exact `schwabe/openvpn` revision that
provided `main`. That revision is not pinned by the available evidence, because
the original wrapper project (`tim06/VPNProtocols`) is deleted and its build
scripts are not published. The published bundle does not resolve that
interpretation; the owner should obtain legal advice if it applies.

## Reference

- Published bundle: https://github.com/RanaGzzz/NetGate/releases/tag/v3.11.0
- GPL-2.0 text: [`../licenses/GPL-2.0.txt`](../licenses/GPL-2.0.txt)
- `ics-openvpn` license: https://github.com/schwabe/ics-openvpn/blob/master/doc/LICENSE.txt
