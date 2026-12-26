# Audio Pipeline & CC0 Sourcing Guide

Brume ships two complementary sound layers:

1. **Synthesised noises** (`core/.../sound/Sources.kt`): deterministic, zero-allocation generators calibrated to `TARGET_RMS = 0.2f`: `BROWN`, `PINK`, `GREY`, `BLUE` (soft treble-tilted noise rolled off above 8.5 kHz for high-pitched tinnitus), `WHITE`, plus pitched `Band` noise.
2. **Recorded CC0 ambiences** (`app/src/main/res/raw/sound_*.ogg`): 11 mono 48 kHz Opus loops built from verified CC0 recordings by `tools/sounds/build_loops.py` and credited in `SOUNDS.md`.

## Licensing rules (F-Droid safe)

Every recorded file bundled in Brume must be **CC0 1.0 (Public Domain Dedication)** so it is unambiguously redistributable on F-Droid without attribution traps or non-commercial clauses.

| Source | Licence | Allowed in Brume | Notes |
| --- | --- | --- | --- |
| **BigSoundBank** (Joseph SARDIN) | CC0 1.0 | Yes | Primary source; high-quality WAV/FLAC field recordings. |
| **OpenGameArt** (filtered to CC0) | CC0 1.0 | Yes | Verify CC0 tag per asset page and record URL in `SOUNDS.md`. |
| **Freesound** (`license:"Creative Commons 0"`) | CC0 1.0 | Yes | Verify CC0 on each recording page; prefer continuous > 60 s recordings without sudden transients. |
| **99Sounds / Free To Use Sounds** | Proprietary royalty-free | No (unless explicit CC0) | Often restricts open-source redistribution. |
| **BBC Sound Effects** | RemArc (personal / educational / research only) | **No** | Incompatible with open-source apps and F-Droid. |

## Verification & quality gates

- **Synthetic DSP unit tests** (`./gradlew :core:test`): `SourcesTest` checks spectral slopes (`WHITE`, `PINK`, `BROWN`, `GREY`, `BLUE`), RMS loudness matching (`TARGET_RMS`), crest bounds, zero DC offset across all noise colours and `bandSource` frequencies, deterministic seeds, and full-stack multi-layer headroom under `SoundEngine`.
- **Recorded loop audit** (`python3 tools/sounds/build_loops.py --verify app/src/main/res/raw`): decodes every bundled `sound_*.ogg` and verifies duration (>= 15 s), DC offset (< 0.01), EBU R128 integrated loudness (`-20.0 ± 3.0 LUFS`), peak (<= 0.99), and wrap-around seam continuity.
