# Bundled Fonts — Provenance and OFL 1.1

NetGate bundles two fonts as Android font resources. Both are licensed under the
SIL Open Font License, Version 1.1.

## Space Grotesk

| Field | Value |
| --- | --- |
| File | `app/src/main/res/font/space_grotesk.ttf` |
| Family / style | Space Grotesk Light |
| Version | 2.000 |
| PostScript name | SpaceGroteskLight-Regular |
| Copyright | Copyright 2020 The Space Grotesk Project Authors (https://github.com/floriankarsten/space-grotesk) |
| License | SIL Open Font License 1.1 (`licenseURL` = https://scripts.sil.org/OFL) |
| Upstream | https://github.com/floriankarsten/space-grotesk |

## Plus Jakarta Sans

| Field | Value |
| --- | --- |
| File | `app/src/main/res/font/plus_jakarta_sans.ttf` |
| Family / style | Plus Jakarta Sans Regular |
| Version | 2.071;gftools[0.9.30] |
| PostScript name | PlusJakartaSans-Regular |
| Copyright | Copyright 2020 The Plus Jakarta Sans Project Authors (https://github.com/tokotype/PlusJakartaSans) |
| License | SIL Open Font License 1.1 (`licenseURL` = https://scripts.sil.org/OFL) |
| Upstream | https://github.com/tokotype/PlusJakartaSans |

## Are the files original, subsetted, or converted?

- Both are single-weight static TTF instances (Light for Space Grotesk, Regular for
  Plus Jakarta Sans), not the full variable font files.
- The bundled files contain **291** glyphs (Space Grotesk) and **285** glyphs
  (Plus Jakarta Sans). These counts are lower than typical full upstream builds, so
  the files appear to be subsetted or normalized instances prepared for the app.
- The exact subsetting toolchain is not recorded in the repository. Treat the files
  as OFL-licensed derivatives and keep the copyright notices intact.
- Neither upstream OFL declaration specifies a Reserved Font Name; the standard OFL
  text is included verbatim in [`../licenses/OFL-1.1.txt`](../licenses/OFL-1.1.txt).

## Requirements

- Keep the copyright line for each font with any redistribution.
- Include the full OFL 1.1 text (done).
- If the fonts are modified and redistributed, the OFL requires the modified
  version to be distributed under the OFL and not to use any Reserved Font Name.
  No Reserved Font Name is declared here.

## Source URLs

- OFL 1.1: https://openfontlicense.org
- Space Grotesk OFL: https://github.com/google/fonts/blob/main/ofl/spacegrotesk/OFL.txt
- Plus Jakarta Sans OFL: https://github.com/google/fonts/blob/main/ofl/plusjakartasans/OFL.txt
