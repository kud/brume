# ADR 0003: Switchable modules, Breathe, and Calm

- Status: accepted (2026-10-31); Calm and Meditation added the same day
- Context: Brume has four pillars (meditation, breathing, tinnitus work, sleep) plus Learn, each a module the person can turn on or off, and the home shows only what is chosen. Inspiration: Breathly's approach (a dark full screen, a shape opening and closing, one word, a timer, a ✕), not its look.

## Decision

- **Modules are switches in About, under "Activities".** Listen is always on and said in words ("Always on"), not shown as a switch that can't move. Breathe and Tones each have a switch with a one-line description; the switch's state is its thumb's place, never a hue. Turning a module off removes its tab; nothing is deleted. A tab whose module goes off, here or from the other phone, falls back to Listen. Setting the pitch from the introduction turns Tones back on.
- **Defaults on.** Tones is on because existing users have it; Breathe is on because it is new and should be found. `Settings.modules` (prefs `module_tones`, `module_breath`).
- **The switches sync**, as one group with one time, later change wins (`SettingsV1.modules` + `modulesAt`, an optional field, so schema 1 still reads; an older file without them never switches anything off). They are preferences about what the app shows, not levels: the same person on two phones wants the same app. Levels and the output-specific balance still never sync (ADR 0002). The last breathing choices (rhythm, length, haptics, sound) stay per phone: they are a last-used choice, not worth a conflict.
- **The bar gains one tab: five, the limit.** Listen, Breathe, Tones, Journal, About. When meditation arrives it does not get a sixth: Breathe becomes "Calm" (« Calme ») and holds both, one entry per practice. Sleep and Learn follow the same rule: no tab beyond five.
- **Breathe (« Souffle »).** Rhythms 4-6 (a longer out-breath), 5-5 (about six a minute) and 4-7-8; lengths 2, 5 and 10 minutes. Timing is `:core` `breath/Breath` and tested: whole breaths only, the count rounded to the nearest, so the total is the chosen length to within half a breath (4-6 and 5-5 exactly; 4-7-8 is 114 s, 304 s or 608 s), and every session ends on an out-breath. 4-7-8 carries a written note to hold only while it is easy.
- **The session view is night mist.** Five thin horizon lines rise as the breath fills and settle as it empties; low alpha, lower at night, nothing filled, nothing bright. One word (« Inspirez », « Retenez », « Expirez »), a written count under it, the time left top right and "End" with a ✕ top left. The screen stays on for the session. Reduced motion: the band rests at mid height and the word and the count carry the rhythm.
- **A light tap at each change**, on by default, optional, skipped when the phone has no vibrator. Needs `VIBRATE`, a normal permission granted at install; no network.
- **Sound underneath goes through the player**, so its fade-in, levels and "Too loud" all hold. Off by default; only offered when a sound is chosen in Listen. If the session started it, ending the session pauses it; a sound already playing plays on. No new audio files, no voice, no chime.

- **Every top-level screen is titled by its tab's label** (Listen, Breathe, Tones, Journal, About), in the serif headline, with an optional quiet line under it (`ScreenTitle`). The brand is not repeated above it: a module's title has to match its tab once tabs come and go, and the brand lives in the launcher icon, the splash, the introduction and the foot of About, where the wordmark signs the version. Tones keeps "Tone pattern · ACRN" as its subtitle.

## Calm, and Meditation (2026-10-31)

- **Breathe's tab becomes Calm (« Calme ») and holds two practices**, Breathe (« Souffle ») and Meditation (EN "Meditate", « Méditation »). The bar stays at five: Listen, Calm, Tones, Journal, About. With both on, two chips at the top of Calm choose the practice (check glyph and weight), remembered per phone (`calm_practice`). With one off, Calm shows the other and no chips. The tab keeps Breathe's icon: the rising mist is what both practices draw.
- **Two switches in About, not one.** Breathe and Meditate each keep their own switch under Activities; Calm goes away only when both are off. Kept apart because someone who uses paced breathing may not want guided text, and the other way round. `Settings.modules` gains `meditation` (pref `module_meditation`, default on), and the synced map gains `MEDITATION`. **Carry-over:** dev.9's `module_breath` is read as it was, so a Breathe someone turned off stays off, and Meditation arrives on for everyone. A sync file from an older version has no `MEDITATION`, which reads as on: an older file never switches anything off. `CalmModulesTest` covers both.
- **Guided by text, not voice.** No audio files, both languages, offline. One short line at a time, centred in the serif, cross-fading (1.2 s, none in reduced motion) to the next, "3 of 7" written under it, time left and ✕ End at the top as in Breathe. The mist stays settled low under the words, never through them.
- **Three short sessions and a timer.** Timing is `:core` `calm/Calm.kt` and tested (`CalmTest`); the words live in strings, one per step (`Guided.lines()`, count checked).
  - Body scan, 9 steps, 375 s: feet, legs, belly and back, hands and arms, shoulders and neck, face, the whole body.
  - Sounds as they are, 7 steps, 300 s: the sounds around; a sound in the ears or head as one sound among the others, noticed for a moment, then attention moves on, with "if that's uncomfortable, rest on your breath instead"; letting sounds come and go; widening when attention catches; resting on the breath or the feet. The step that names the inner sound is the shortest (30 s, tested): never a long, close focus on tinnitus.
  - Back to the breath, 6 steps, 240 s.
  - Timer, 5, 10, 15 or 20 min, exact: 20 s settling ("Settle in."), the quiet middle, 20 s return ("Slowly come back."). The mist rises over the first 20 s and settles over the last 20 s.
  - Every session's first line says it can stop at any time and where End is; the setup screen says it again, and that there is no wrong way to do this. Every step lasts at least 30 s: time to read, then rest.
- **Wording.** Plain, warm, no promise, nothing about what it does to tinnitus. Based on the attention-and-acceptance exercises in the mindfulness programmes listed in docs/SOURCES.md (an RCT against relaxation; clinic gains tracked acceptance); the app names no programme and never calls it a therapy.
- **Taps, no chime.** With vibration on: a light tap at each new line (guided) or at the start and the end (timer). No chime: the timer's end is already soft, a tone after silence can startle someone listening for their tinnitus, and the tap reaches closed eyes. Revisit only if asked, synthesised in `:core` like the other sounds.
- **Sound underneath** works exactly as in Breathe and shares its code: through the player, so fade-in, levels and Too loud hold; only offered when a sound is chosen; ended with the session only if the session started it.
- Last meditation choices (session, timer length, vibration, sound) stay per phone, like Breathe's.

## Consequences

- Unverified on a phone: haptic strength on a real vibrator, how the band reads at the lowest brightness, and whether a 10-minute 4-7-8 is too long for most people (a candidate for capping it at 2 or 5).
- Unverified on a phone: whether a line is long enough to read and short enough to rest after, the cross-fade at night, and whether a 30 s step reads as hurried.
- The home screen is still Listen; a home that lists the chosen modules comes with the second module (still to do after Calm).
