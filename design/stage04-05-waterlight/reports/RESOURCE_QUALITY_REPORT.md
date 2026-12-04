# Resource Quality Report

| Check | Result |
|---|---|
| ZIP CRC and extraction comparison | PASS; executed by the checked-in generator |
| Reference PNG decode/dimensions | PASS; both are 941×1672 |
| Reference SHA identity comparison | NOT RUN; waived by user |
| Internal SHA256SUMS | PASS; lists all pack inputs other than itself and the archive |
| Manifest paths and resource IDs | PASS; A01–A15 and B01–B18 resolve |
| SVG XML parsing | PASS |
| PNG transparency, dimensions, and channels | PASS |
| Flow/normal maps | PASS; 256×256 RGB8 |
| Alpha masks | PASS; grayscale L8 with a clear zero-to-high-alpha range (coverage masks reach 255; softened bloom masks exceed 220) |
| LUT textures | PASS; 256×16 RGBA8 |
| Duplicate payload scan | PASS; no duplicate files among pack assets |
| Missing IDs/files | PASS; none |

The reproducible generator creates resources, previews, reports, internal checksums and the ZIP.
