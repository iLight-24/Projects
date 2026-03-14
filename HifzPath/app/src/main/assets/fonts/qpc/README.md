# QPC V2 Page Fonts for Mushaf Rendering

This directory should contain **604 `.ttf` font files** — one for each page of the
standard Uthmani Mushaf (Hafs narration, as printed by the King Fahd Complex).

## Expected Files

```
p1.ttf    ← Page 1 (Al-Fatiha)
p2.ttf    ← Page 2 (Al-Baqarah begins)
...
p604.ttf  ← Page 604 (An-Nas)
```

## How to Obtain

These fonts are the **QPC V2** (Quran Printing Complex Version 2) page fonts,
also commonly known as "QCF" (Quran Complex Fonts). They can be obtained from:

1. **Quran.com API / GitHub**: The fonts used by quran.com's text mode.
   Download from: `https://github.com/nicedoc/quranfonts` or similar community repos.

2. **King Fahd Complex (KFGQPC)**: The official source.
   Website: https://qurancomplex.gov.sa/

3. **Tanzil Project**: https://tanzil.net/

## Naming Convention

The files **must** be named `p{pageNumber}.ttf` (e.g., `p1.ttf`, `p2.ttf`, ..., `p604.ttf`).
This matches the naming expected by `QcfFontProvider.kt`.

If the fonts you download use a different naming like `QCF_P001.ttf`, rename them:
```bash
# Example rename script (bash)
for i in $(seq 1 604); do
  padded=$(printf "%03d" $i)
  mv "QCF_P${padded}.ttf" "p${i}.ttf"
done
```

## How It Works

Each font maps specific Unicode code points (from the Private Use Area or 
Arabic Presentation Forms) to perfectly calligraphed, pre-stretched word glyphs.
The `qcfText` field in the mushaf database stores these mapped characters per word.

When Jetpack Compose renders `Text(text = word.qcfText, fontFamily = pageFont)`,
the font draws the perfectly justified Mushaf word, complete with Kashida stretching.
