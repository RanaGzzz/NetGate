# Asset Attribution

This page records what is known about the visual assets in the repository. It does
not invent provenance where evidence is missing. The four screenshots listed as
protected in the remediation brief were not read, changed, or re-encoded.

## `docs/assets/netgate-icon.svg`

- The shield glyph uses the Google Material Design "shield" icon path
  (`M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5L12,1z`) and a
  check-mark path in the same 24×24 icon grid.
- Google Material Icons are licensed under **Apache-2.0** (Copyright Google LLC).
  The surrounding background, gradients and layout are NetGate-specific.
- Attribution: "Shield icon from Google Material Design Icons, Apache-2.0."
- License text: [`../licenses/Apache-2.0.txt`](../licenses/Apache-2.0.txt)

## Iconsax Two Tone bottom navigation icons

- Authentic Iconsax Two Tone vector assets are provided by the MIT-licensed
  `io.github.being-eyram:iconsax-android:1.0.0` wrapper. The underlying icon designs
  are used under the Iconsax Free License (https://iconsax.io/): free for personal
  and commercial use in finished products, with no attribution required for an app.
  The icons are not resold or redistributed as standalone files.
- NetGate draws the two Iconsax layers with its active theme colors instead of the
  wrapper's baked preview color. No separate hardcoded icon palette is used.

## AI-generated launcher artwork

Three JPEG assets carry C2PA metadata stating "Created by Google Generative AI":

- `app/src/main/res/drawable/ic_launcher_foreground_art_1794700096870.jpg`
- `app/src/main/res/drawable/netgate_futuristic_icon_1794809627987.jpg`
- `app/src/main/res/drawable/netgate_shield_icon_1795134160529.jpg`

The project owner states that AI tools were instructed to create launcher artwork
and visual assets under the owner's direction (see
[`../provenance/AI_DEVELOPMENT_AND_ASSET_PROVENANCE.md`](../provenance/AI_DEVELOPMENT_AND_ASSET_PROVENANCE.md)).
This records owner direction; it is not a claim of exclusive copyright over
AI-generated output, and the C2PA marker is retained as the factual origin record.

## Launcher icons (`app/src/main/res/mipmap-*`)

- `ic_launcher*.png` (default, amber, neon, violet) are generated from the
  NetGate icon and app theme variants.
- No embedded provenance metadata was found in these PNGs. Exact generation method
  is not established by evidence.

## `docs/visual-verification/`

- `00_style_picker.jpg` … `06_liquid.jpg` and `index.html` are UI style-picker
  preview renders used during design review. They are renders, not device
  screenshots, and are not shipped in the APK.

## `docs/screenshots/` (protected)

- `dns.png`, `firewall.png`, `usage.png`, `websites.png` are the README screenshots.
  They are left byte-for-byte unchanged and unstaged as found.
- Their exact capture method (device vs. generated mock) is **not established by
  evidence** and is not claimed here.

## Unresolved

- The PNG launcher icons and the four README screenshots have no embedded
  provenance metadata. Their generating method cannot be confirmed beyond the
  owner's general statement that AI tools helped create visual assets.
