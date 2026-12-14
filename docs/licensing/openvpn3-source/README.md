# OpenVPN 3 Core — Source Correspondence (MPL-2.0 route)

This page records how to obtain the source for the OpenVPN 3 core that ships
inside NetGate as `libovpn3.so`, and the obligations that apply. NetGate uses the
**MPL-2.0** route of the upstream dual license.

## Component

- Native library in the release APK: `lib/<abi>/libovpn3.so`
- Contained in the dependency: `io.github.tim06:vpnprotocols-openvpn:3.0.4`
- Build provenance: produced from the `schwabe/ics-openvpn` build project, which
  consumes OpenVPN 3 as a git submodule.
- Upstream license: `MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception`

## Identified upstream source revision

| Item | Value |
| --- | --- |
| Repository | https://github.com/OpenVPN/openvpn3 |
| Commit | `e43f5fb468633faea6d3e87cebe384118a8aa652` |
| Commit date | 2025-04-25 |
| Commit subject | `chore(deps): update dependency chriskohlhoff/asio to asio-1-34-2` |
| Core version string | `3.12_git:master` |
| Copyright notice | `Copyright (C) 2012- OpenVPN Inc. All rights reserved.` |
| SPDX identifier | `MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception` |

The commit was verified to exist in the upstream `OpenVPN/openvpn3` repository and
to carry the same `OPENVPN_VERSION` string (`3.12_git:master`) that the binary
reports. The `schwabe/openvpn3` submodule pin points at this pristine upstream
commit; no fork-specific patch is recorded against it.

## How to obtain the corresponding source

```sh
git clone https://github.com/OpenVPN/openvpn3.git
cd openvpn3
git checkout e43f5fb468633faea6d3e87cebe384118a8aa652
```

A source archive for the same revision is available from:

```
https://github.com/OpenVPN/openvpn3/archive/e43f5fb468633faea6d3e87cebe384118a8aa652.tar.gz
```

The license text is at `LICENSE.md` and `LICENSES/MPL-2.0.txt` in that archive. A
verbatim copy of the MPL-2.0 text is also in
[`../licenses/MPL-2.0.txt`](../licenses/MPL-2.0.txt).

## Other components inside `libovpn3.so`

| Component | Version | License | Source |
| --- | --- | --- | --- |
| OpenSSL | 3.5.1 (1 Jul 2025) | Apache-2.0 | `schwabe/platform_external_openssl` commit `29343663996ebebf9657fac104c703df8a2da515`; upstream https://github.com/openssl/openssl |
| Asio | bundled with OpenVPN 3 | Boost Software License 1.0 | https://github.com/chriskohlhoff/asio |
| LZ4 | bundled with OpenVPN 3 | BSD-2-Clause | https://github.com/lz4/lz4 |

OpenSSL 3.x is Apache-2.0, so the AGPL section 7 OpenSSL exception is not needed
for this build. It is retained in the notices for completeness.

## MPL-2.0 obligations that apply to NetGate

Under MPL-2.0, the license is file-level: only the MPL-covered source files must
be made available, and they may be combined into a larger work distributed under
other terms. To comply:

1. Make the Source Code Form of the OpenVPN 3 files available to recipients. The
   upstream repository at the exact commit above is offered as that source. NetGate
   must keep this reference reachable (or ship the source archive alongside releases).
2. Include the MPL-2.0 license text and copyright notice (done).
3. If any MPL-covered file was modified, those modifications must also be
   published under MPL-2.0. See the limitation below.
4. Do not imply endorsement by OpenVPN Inc.; the OpenVPN name is a trademark of
   OpenVPN Inc.

## Provenance limitations (do not overstate)

- The exact `tim06/VPNProtocols` build project is deleted from GitHub and was not
  archived. We cannot see Timur Hojatov's exact build scripts or any local edits he
  may have made to the OpenVPN 3 source before compiling.
- The identified upstream commit `e43f5fb4` is the revision the `ics-openvpn`
  submodule resolved to during the OpenSSL 3.5.1 build window, and it matches the
  binary's version string and copyright notice. This is strong but not a bit-for-bit
  reproducibility proof.
- **No wrapper-specific modification to the OpenVPN 3 files is established by
  evidence.** No corresponding modifications are therefore published. If the
  original builder later confirms local patches, those patches must be added here
  under MPL-2.0.

## Reference

- Wrapper AAR SHA-256: `bea13e6de67d215a775ea0e17f36d1bccdae20ef76437e6ae3f52af6a54a292b`
- `libovpn3.so` (arm64-v8a) SHA-256: `48747aed3031f99a3a3b1ed39f0829d4d95188d82125546b385e4f7eae69de7c`
