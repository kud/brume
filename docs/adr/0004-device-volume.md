# ADR 0004: The device sets the volume

- Status: accepted (Erwann, 2026-12-28). Replaces the levels per output of ADR 0002; its balance stands.
- Context: Brume had a volume of its own on top of the phone's or the television's, so the volume keys seemed to do nothing, and each output kept its own levels. Erwann, 2026-12-28: « On a le volume normal choisi par le device + un pourcentage pour chaque son quand on a plusieurs sons ».

## Decision

- **No volume in the app.** Sounds play at the top level `LevelRules` allows (-6 dBFS) and the volume keys do the rest, playing or not (`volumeControlStream`).
- **One percentage per sound, only while several play together**: plain and independent, 0 to 100 %. A new sound starts at 100 %. A sound left alone goes to full over a fade-in; its percentage comes back with the next sound.
- **Headroom by count, never by slider.** Each of n sounds gets 1/n of the headroom, so all of them at 100 % ask for no more than one alone, and moving one slider moves nothing else.
- **Fixed levels beside the mix** (`SideLevels`): music at 0.5, a bell peaking at 0.25. With a full mix the sum stays under full scale (`FullLevelTest`). The tone pattern plays 12.5 dB under a noise at full, where its sharpest pitch weighs the same to the ear as brown noise (`TonePattern.LEVEL`).
- **"Too loud" cuts, and lowers nothing after**: there would be no way back up. Its message says to turn the volume down first.
- **The first start after the update takes 12 seconds to rise**, once: it is louder than the levels it replaces.
- **Old levels become percentages**: the loudest of a mix at 100 %, the others as many dB below it as they were. The old values stay stored and are never written again.
- **On a television** there are no sliders: everything is at 100 %.
- **Kept apart: the pitch finder's test tones**, with their own cautious level, starting from silence.

## Consequences

- Plugging headphones in still pauses the sound. The phone keeps a volume per output, and Brume no longer softens a new one.
- With several sounds each is softer than it would be alone, by the same amount for all.
