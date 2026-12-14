# NetGate Licensing and Source Availability

This folder collects the third-party licensing material for NetGate. It is a
technical compliance record, not legal advice.

## What is here

| Path | Contents |
| --- | --- |
| [`../../THIRD_PARTY_NOTICES.md`](../../THIRD_PARTY_NOTICES.md) | Master list of runtime and build/test dependencies with versions and licenses. |
| [`licenses/`](licenses/) | Verbatim license texts (Apache-2.0, MPL-2.0, GPL-2.0, MIT, BSD-2-Clause, OFL-1.1, and component-specific notices). |
| [`openvpn3-source/`](openvpn3-source/) | OpenVPN 3 core source correspondence and the MPL-2.0 route. |
| [`gpl-launcher/`](gpl-launcher/) | Status of the bundled `pie_openvpn` launcher and its published corresponding-source bundle. |
| [`wireguard-wg-quick/`](wireguard-wg-quick/) | Identification, provenance and GPL-2.0 status of the bundled `libwg-quick.so`, with binary SHA-256 values. |
| [`fonts/`](fonts/) | Bundled font provenance and OFL 1.1 notices. |
| [`assets/`](assets/) | Artwork and screenshot attribution. |
| [`provenance/`](provenance/) | Owner-directed AI development and asset provenance statement. |

## How to obtain required source code

1. **OpenVPN 3 core (`libovpn3.so`)** — MPL-2.0 route. The most likely upstream
   source revision and clone instructions are in
   [`openvpn3-source/README.md`](openvpn3-source/README.md). The full MPL-2.0 text
   is in [`licenses/MPL-2.0.txt`](licenses/MPL-2.0.txt).
2. **OpenSSL 3.5.1** — Apache-2.0. The source commit identifier is recorded in
   [`openvpn3-source/README.md`](openvpn3-source/README.md). The Apache-2.0 text is
   in [`licenses/Apache-2.0.txt`](licenses/Apache-2.0.txt).
3. **`pie_openvpn` launcher** — GPL-2.0 lineage. The corresponding-source bundle
   `netgate-3.11.0-pie-openvpn-gpl-source.zip` is published on the
   [v3.11.0 release](https://github.com/RanaGzzz/NetGate/releases/tag/v3.11.0).
   Details and the combined-work caveat are in
   [`gpl-launcher/README.md`](gpl-launcher/README.md). The GPL-2.0 text is in
   [`licenses/GPL-2.0.txt`](licenses/GPL-2.0.txt).
4. **WireGuard `libwg-quick.so`** — GPL-2.0. The source is the WireGuard for
   Android tag `1.0.20260102` plus the `wireguard-tools` submodule commit
   `e2ecaaa7…`. Clone instructions and binary hashes are in
   [`wireguard-wg-quick/README.md`](wireguard-wg-quick/README.md). The GPL-2.0
   text is in [`licenses/GPL-2.0.txt`](licenses/GPL-2.0.txt). The
   corresponding-source archive
   [`netgate-3.11.0-wireguard-wg-quick-gpl-source.zip`](https://github.com/RanaGzzz/NetGate/releases/download/v3.11.0/netgate-3.11.0-wireguard-wg-quick-gpl-source.zip)
   (53,331 bytes, SHA-256 `ee9698c4e14a50f09373b03ca97c9f0fc8160fe6b17981a50ea133efcd9c647b`)
   is **published** on the v3.11.0 release on 2026-12-14, and the download was
   verified against the prepared bytes. Whether that separate asset satisfies the
   GPL-2.0 section 3 route for the binary already shipped in the APK needs legal
   confirmation.
5. **WireGuard `libwg.so`** — `GPL-2.0 OR MIT`, plus BSD-2-Clause
   `ndk-compat/compat.c`. NetGate selects the MIT option, so this component has
   no GPL-2.0 corresponding-source duty. The MIT text is in
   [`licenses/MIT.txt`](licenses/MIT.txt); the BSD-2-Clause text is in
   [`licenses/BSD-2-Clause.txt`](licenses/BSD-2-Clause.txt). The source is
   `wireguard-tools` at commit `e2ecaaa7…`. This election does not apply to
   `libwg-quick.so`.
6. **Fonts** — SIL Open Font License 1.1. See [`fonts/README.md`](fonts/README.md).
   The OFL text is in [`licenses/OFL-1.1.txt`](licenses/OFL-1.1.txt).

## NetGate's own project license

This folder and the notices file do **not** choose a license for NetGate's own
source code. No root `LICENSE` file is present. The project-wide license is an
owner decision and must not be inferred from this material.

## Note on the wrapper AAR

The dependency `io.github.tim06:vpnprotocols-openvpn:3.0.4` declares Apache-2.0
in its POM. That declaration covers only the wrapper's Kotlin/Java code. It does
**not** cover the bundled native components:

- `libovpn3.so` — OpenVPN 3 core (MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception).
- OpenSSL 3.5.1 (Apache-2.0), Asio (Boost-1.0) and LZ4 (BSD-2-Clause) inside the same library.
- `assets/pie_openvpn.*` — the `minivpn` launcher (GPL-2.0 heritage).

Do not rely on the wrapper's Apache-2.0 declaration to satisfy those components.
