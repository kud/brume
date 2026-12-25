# Motifs, the build spec

> **The images here must not reach `main`.** This branch (`design/motifs`) is a reference: no pull request, never merged. Copy the values and the drawing rules into the app, and leave `stills/`, `icons/` and `src/` behind. The one image that ships is the launcher icon, once chosen, as a vector drawable.

The idea: every sound is a pattern. You touch patterns to make a mix, and the same patterns become the faders that set it. Nothing of the old look stays: no mist, landscape, orb or slide from the right.

- Look first: `stills/board-sounds.png`, `board-breath.png`, `board-journal.png`, `board-settings.png`, `board-first.png`, `board-day.png`, then `motifs.png`, `states.png` and `icons.png`. Every screen is also a still of its own (412 x 916 dp at 2x).
- `src/` is the source: open `src/index.html` in a browser (`?day=1` for day). `node src/shots.mjs` renders and fails on anything cut; `node src/contrast.mjs` fails under a contrast bar.
- When a still and this text differ, the text wins. Stills are HTML, not the app; nothing here has run on a phone.

## 1. Rules that make today's defects impossible

| Defect measured today | Rule |
| --- | --- |
| « Trop fort » at 1.07:1 to 2.81:1 at night | One style everywhere: `text` on `ground` with a 2 dp `text` border, 16.06:1 at night, 14.55:1 by day. It never sits on a motif, never takes an alpha or a tint, never dims with a session. |
| « Sifflement » and the timer's minutes cut in French | A choice is never narrower than its label. A row of choices that does not fit wraps to a second line. No `maxLines = 1` and no ellipsis on any control. |
| « Trop fort » cut to « Trop » at large text | From font scale 1.3 the two bottom buttons stack, full width. |
| Home's last rows and the journal's Save unreachable at 2.0 | A screen's body scrolls when it is taller than its room. The bottom bar and the tab bar stay outside the scroll. |

**`NoScrollTest` has to change.** It bans scrolling, which is what makes content unreachable at 2.0. Replace it with one shared `ScreenBody`, the only place allowed to call `verticalScroll`, and extend `FitTest` so that every control is reachable at 1.0, 1.3 and 2.0, on 360 x 780 dp, in French. At 1.0 on 412 x 916 dp every screen drawn here fits without scrolling. On 360 x 780 dp the fullest scroll by up to 54 dp.

## 2. Colour

Night runs from 22:00 to 06:00 and with the system's dark theme; day otherwise. No dynamic colour. Three opacities exist and no others: a fader's unfilled part (42 %), the veil behind a sheet (60 % black), and a meditation's dimmed window.

| Token | Night | Day | Used for |
| --- | --- | --- | --- |
| `ground` | `#0C0E13` | `#F2EEE4` | screen, sheets, name plates |
| `card` | `#1A1E27` | `#E2DCCD` | rows, tab bar |
| `line` | `#7A8190` | `#6E695D` | borders of controls, empty tracks |
| `text` | `#EDEAE2` | `#1B1D22` | text, secondary border |
| `muted` | `#B4B7BE` | `#4E5158` | second lines, tabs not selected, disabled text |
| `solid` | `#EDEAE2` | `#1B1D22` | primary button, anything selected |
| `onSolid` | `#12141A` | `#F2EEE4` | text on `solid`, `blue` and `ochre` |
| `blue` | `#8FB2D8` | `#2C5B8A` | breath out, « la place prise », decibels under 85 |
| `ochre` | `#DDB473` | `#8A5C14` | breath in, « son volume », decibels from 85 |
| `focus` | `#FFFFFF` | `#000000` | focus ring |

Motif tones: two hues on a ladder of lightness. A tone never means anything on its own.

| Tone | Night ground | Night ink | Day ground | Day ink |
| --- | --- | --- | --- | --- |
| `b1` | `#1C2E46` | `#7FA6D2` | `#2C5B8A` | `#BBD5EE` |
| `b2` | `#15202F` | `#6C92BD` | `#CADDEE` | `#2C5B8A` |
| `b3` | `#2B4668` | `#9DBBDA` | `#7FA9D0` | `#143252` |
| `o1` | `#3A2A14` | `#C49A5A` | `#E8B75A` | `#69440B` |
| `o2` | `#251C10` | `#B28B4B` | `#F3DDB0` | `#8A5C14` |
| `o3` | `#5A4120` | `#DDB676` | `#A8711F` | `#FDF1DA` |

### Contrast, measured

WCAG 2.2 ratios computed by `src/contrast.mjs`. The bar is 4.5 for text, 3 for shapes and borders.

| Pair | Night | Day | Bar |
| --- | --- | --- | --- |
| text on ground | 16.06 | 14.55 | 4.5 |
| text on card | 13.88 | 12.33 | 4.5 |
| muted on ground | 9.61 | 6.86 | 4.5 |
| muted on card | 8.31 | 5.81 | 4.5 |
| onSolid on solid | 15.31 | 14.55 | 4.5 |
| onSolid on blue | 8.35 | 6.10 | 4.5 |
| onSolid on ochre | 9.51 | 5.00 | 4.5 |
| line on ground | 4.94 | 4.72 | 3 |
| line on card | 4.27 | 4.00 | 3 |
| solid on card | 13.88 | 12.33 | 3 |
| blue on ground | 8.76 | 6.10 | 3 |
| ochre on ground | 9.97 | 5.00 | 3 |
| focus on ground | 19.30 | 18.13 | 3 |
| motif `b1` | 5.42 | 4.67 | 3 |
| motif `b2` | 5.07 | 5.08 | 3 |
| motif `b3` | 4.84 | 5.28 | 3 |
| motif `o1` | 5.34 | 4.67 | 3 |
| motif `o2` | 5.34 | 4.36 | 3 |
| motif `o3` | 4.99 | 3.72 | 3 |

Words never sit straight on a motif: always on a plate of `ground`, or of `solid` when selected. The unfilled part of a fader is decoration and has no bar: the line and the word carry the level.

## 3. Type

**Bricolage Grotesque**, variable, SIL Open Font License 1.1 (`src/fonts/bricolage-grotesque-OFL.txt`). Bundle the variable TTF from the upstream project in `res/font/`, drop `instrument_sans.ttf` and its licence, and ship the OFL text with the credits. Set width 100 and optical size 14 explicitly, then compare one screen with its still. Check that the file carries U+202F and U+2212.

| Style | Size / line (sp) | Weight | Tracking | Used for |
| --- | --- | --- | --- | --- |
| `display` | 58 / 58 | 700 | -0.03 em | breathing cue |
| `title` | 38 / 41 | 700 | -0.03 em | a tab's title |
| `titleSub` | 30 / 32 | 700 | -0.02 em | a page inside a tab |
| `figure` | 34 / 40 | 600 | 0 | breathing count |
| `heading` | 18 / 23 | 700 | 0 | a group's heading |
| `body` | 17 / 23 | 500 | 0 | text; buttons at 700, row names at 650 |
| `label` | 16 / 22 | 500 | 0 | second lines; tile names at 650, choices at 600 (750 selected) |
| `small` | 15 / 20 | 500 | 0 | ends of a scale, the decibel note |
| `tab` | 14 / 14 | 600 | 0 | tab names (750 selected) |

- Nothing below 14 sp. Every number that ticks uses `tnum`.
- Everything is in sp and follows the font scale, with two caps. Titles and `display` stop at 1.25, being large already. `tab` stops at 1.3, because four tabs share one line; the icon and the page's title say the same thing.

## 4. Space and shape

Margins 20 dp. Gaps: 8 between rows, 12 between tiles and between bottom buttons, 14 between groups. Smallest target 48 x 48 dp. One exception: the cells of the 0 to 10 scale are about 30 x 48 dp, so the whole scale is one control that also takes a drag.

| Part | Size (dp) | Radius |
| --- | --- | --- |
| Resume tile | full width x 124 | 30 |
| Sound tile | 116 x 120 (107 on « Les 15 sons », 113 on home while playing) | 26 |
| Fader | 116 x 296 | 26 |
| Name plate | at least 32 high, 12 side padding, 8 from the edges | 16 |
| Bottom button | at least 64 high, two equal halves | 24 |
| Choice | at least 52 high, 1.5 border | 16 |
| − and + | 56 x 56, 2 border | 18 |
| Row | at least 60 high | 18 |
| Tab bar | 72 high, 14 from the sides and the bottom inset; indicator 6 inside | 28, indicator 22 |
| Sheet | full width, 2 `line` on top | 30 on top |
| Slider | track 12, thumb 14 x 28, target 48 | 6, 7 |

The heights of tiles, faders and day cells scale with the width: height x (width / 412), up to 600 dp. From 600 dp the content keeps a 560 dp column, centred.

## 5. Components

See `stills/states.png`.

**Tile.** The motif fills it; the name sits on its plate, bottom left.
- Idle: as drawn. Pressed: scale 0.97. No ripple.
- Selected and playing: 2 dp gap then a 3 dp `solid` ring, plate in `solid`, a tick before the name.
- Selected and paused: the same, with a pause glyph instead of the tick.
- Focus: 3 dp gap then a 4 dp `focus` ring. On a selected tile it replaces the ring; the plate and the tick still say selected.
- Tiles are never disabled.

**Fader.** A tile grown tall. The motif is drawn twice in the same place: full strength from the bottom up to the level, 42 % opacity above. A 4 dp `solid` line with 2 dp of `ground` on each side marks the level. The motif never moves, only the cut does.
- Drag anywhere, up is louder, relative to where the finger lands: a touch never jumps the level. Steps of 5 %. A tap on the name opens that sound's sheet (level, tone, remove).
- The plate on top says the level in words (très doux, doux, moyen, fort, très fort), or « en pause ».
- When the page scrolls for any reason, faders lie down: full width x 88 dp (176 at 2.0), one per line, dragged sideways, « Pluie, très doux » on one plate. A drag then never fights the scroll. See `bigplay-night.png`.
- With one or two sounds, « Ajouter un son » takes the next column. From three, it becomes a row below, and faders share the width down to 84 dp each, then lie down.

**Buttons.** Primary: `solid`, one per screen at most. Secondary: 2 dp `text` border on `ground`. Disabled: dashed `line` border and `muted` text.

**Bottom bar.** Primary on the left, « Trop fort » on the right, always there. **As long as anything sounds, every screen shows it**, sheets and settings included. A screen with no action of its own shows « Pause » on the left. When « Trop fort » needs the place of a secondary button, that button moves up into the body. Stacked, « Trop fort » is the lower one. No sound, no « Trop fort ».

**Tab bar.** Four tabs, present everywhere except the first run and a tinnitus search. Selected: `solid` indicator, heavier name. Touching the selected tab returns to its first page. Each tab keeps its place when you leave it.

**Choices.** Selected: `solid`, a tick, a heavier weight. Switch: when on, the thumb is on the right and larger.

**Rows.** `card`, a name, one line of live state, then a chevron (opens), a switch or a +.

**Icons.** 24 dp grid, 2.2 stroke, round caps.

## 6. Motion

One curve, cubic-bezier(0.2, 0, 0, 1), for everything a finger starts. Nothing it starts lasts more than 230 ms, and input is live from the first frame. No spring, no stagger, no overshoot.

| Change | Motion | If interrupted |
| --- | --- | --- |
| Launch | home fades in, 180 ms after 40 ms; no hold, no title card | home already takes touches |
| Press | scale to 0.97 in 80 ms, back in 120 ms | goes back from where it is |
| Tile selected | ring and plate fade, 120 ms | reverses from its current opacity |
| Change tab | old page out in 70 ms, new one in over 130 ms, sliding 28 dp from its side of the bar | the newest tap wins: the page on screen leaves from its current opacity and offset |
| Open or close a page | the same, 28 dp from the right; towards the right going back | same; predictive back drives it with the finger |
| Tab indicator | slides, 200 ms | retargets from its current position |
| Resume tile to faders | the tile's bounds grow, 230 ms; its motif keeps its scale and origin; the rest fades through | reverses from the current bounds |
| Bottom bar in or out | rises 24 dp and fades, 180 ms | reverses |
| Sheet | rises, 220 ms, with its veil | follows the finger, then settles in 180 ms |
| Fader, slider, dial | follows the finger, 0 ms; by − and + 120 ms | retargets |
| « Trop fort » | **0 ms** for the sound, 120 ms for the picture | cannot be undone |
| Breathing arches | the length of each breath, sine in and out | ending fades them in 180 ms |

- Two texts never overlap in a cross-fade: one is gone before the other comes.
- Animate from the current value (`Animatable`, `updateTransition`); never restart from the beginning.
- These are pictures. The sound's own fades do not change: 3 s in, 0.25 s to pause, 1 s to remove, 5 min at the end of the timer.
- This replaces the durations, the slide and the ambient art of `docs/motion.md`: update it with the build.

**Reduced motion** (animator scale 0). Never nothing: a change keeps a plain 100 ms fade, driven by a clock that ignores the animator scale. No slide, scale or growth; the resume tile becomes faders by fading. In breathing, the four arches keep their full size and fill one at a time, a quarter of the breath each, with the word and the count. A drag still follows the finger.

## 7. Large text and TalkBack

From font scale 1.3: bottom buttons stack, tiles go two per row, choices wrap, faders lie down, the 0 to 10 scale becomes − value +, the 30 days go four per row. From 1.7, choices go one per line. See the three `big*` stills, drawn at 2.0.

Labels are given in French; the English follows the same shape. Reading order: title, body, bottom bar, tabs. When the bar appears, focus stays put.

| Element | Role | Says |
| --- | --- | --- |
| Tile | toggle button | « Pluie, activé » or « désactivé » |
| Resume tile | button | « Dormir. Brun et Pluie, 45 minutes. Lancer » |
| Fader | adjustable (`progressBarRangeInfo`, `setProgress`) | « Niveau de Pluie, très doux, 25 % ». Actions: « Régler le timbre », « Retirer » |
| Trop fort | button | « Trop fort. Coupe le son tout de suite » |
| Choice | radio button in a `selectableGroup` | « 45 minutes, sélectionné » |
| Row | button, one node | « Rappel du journal, désactivé » |
| Row with a switch | switch, one node | « Voix, activé » |
| 0 to 10 scale | adjustable | « La place prise par le son, 4 sur 10 », or « non renseigné » |
| Decibel dial | adjustable, by 5 | « 100 décibels. Concert rock, dans le public. Environ 15 minutes par jour sans protection » |
| Tab | tab | « Sons, onglet 1 sur 4, sélectionné » |
| Breathing cue | polite live region | the word only (« Inspirez »), not the count nor the time left |
| Day in « 30 jours » | button | « 24 décembre, place 4 sur 10, volume 3 sur 10 », or « rien de noté » |
| Motifs, arches, step marks | none | hidden; the steps say « 3 sur 6 » |

After « Trop fort », announce « Arrêté. Le prochain départ sera plus doux. » and show the same words where the time left was. The other statuses use the same place: « En pause : le casque ou le haut-parleur a changé. », « En pause : une autre application joue. », « La minuterie est terminée. »

## 8. Where everything goes

Today's eight entries, on four tabs:

| Today | From now on |
| --- | --- |
| Dormir | **Sons**: the resume tile from 22:00 to 06:00; always first in « Mes mélanges » |
| Se poser | **Sons**: the resume tile the rest of the day; always second in « Mes mélanges » |
| Tons | **Sons**: third link at the foot |
| Respirer | **Souffle**: the five rows |
| Méditer | **Souffle**: the four boxes below |
| Journal | **Journal**: first page |
| Mon acouphène | **Journal**: second page |
| Comprendre | **Journal**: third page |

« Quand consulter » is both in Comprendre and in Réglages.

What was listed but absent:

| Feature | Place |
| --- | --- |
| Until morning | Minuterie, its own row, stops at a chosen time (07:00 at first) |
| Other lengths | Minuterie: 10 min to 3 h, or steps of 5 min up to 12 h |
| 30-day view | Journal, « 30 jours » beside the title. It replaces the week arrows; a day opens from there |
| CSV export | Réglages, Sauvegarde, « Exporter le journal »; also from « 30 jours » |
| Daily reminder | Réglages, « Rappel du journal », off at first. Ask for the notification permission only when it is switched on |
| More than four tinnitus profiles | Acouphène, « Mes autres sons »: a scrolling list, no limit |

**Not placed, to be decided:**
- **The advice deck** (« Une carte à la fois »). The same kind of card opens from the topics.
- **The mix's overall volume.** Each sound has its fader and the phone has its keys. If kept, it goes in « Sortie du son ».
- **The journal tag that leads to a card** (« Vous avez noté… »). It could be one line under the tags, once saved.

## 9. Screens

Names in brackets are those of the stills.

**Launch** (`launch`). The system splash with the launcher icon on `ground`, no added wait, then home's fade.

**Sons** (`home`, `homeplay`). Silent: a touch on a tile starts that sound and stays here; another touch adds the next. The resume tile starts its mix and opens « En lecture ». Playing: the resume tile becomes « En lecture » with a chevron, the tiles in the mix are selected, and a touch removes them. The nine tiles are Brun, Pluie, Mer, Vent, Feu, Oiseaux, Rose, Train, Nuit d'été; they never reorder.

**En lecture** (`play`, `layer`). Faders, then the timer, the output and « Garder ». The time left opens Minuterie. The timer shows Sans, 20, 45, 90 and « Autre »; another length in use replaces « Autre » with its value. Back returns to the tiles.

**Les 15 sons** (`sounds`). All at once, noises first. A comfort sound made in Acouphène comes sixteenth, with the `band` motif. Removing the last sound stops playback.

**Mes mélanges** (`mixes`, `mixedit`, `mixdel`). « Garder » saves at once under the sounds' names (« Brun + Pluie », then « Brun + Pluie 2 ») and offers « Renommer ». The three dots open name, replace and delete. An empty name keeps the old one. Deleting is immediate, and « Annuler » stays until the next action or until you leave: no countdown. Dormir and Se poser can be changed, not renamed or deleted. Empty: « Aucun mélange gardé. Lancez un son, puis touchez Garder. » A mix holds sounds, levels, tones and timer, never the phone's volume. If one plays while « Annuler » shows, « Annuler » sits above the bottom bar.

**Minuterie** (`timer`). « Sans » is a choice like another; the one in use is selected. The line under the figure always says when the sound stops.

**Sortie du son** (`output`). Balance per output; « Centrer » is disabled at the centre.

**Tons** (`tones`). Pattern or reference tone; pitch by − and + (they repeat when held) and by slider; level, trims, timer, « Le principe ». Tones and sounds never play together: starting one ends the other. Leaving pauses it.

**Souffle** (`breathe`, `breathset`, `breath`, `breathend`). The small drawing is the rhythm to scale: up is in, a box is a hold, down is out. A row opens its settings, already on the last ones used, with « Commencer ». Every option of today stays; exercises with a hold add their safety note, and 4-7-8 stays at four cycles. In a session, four nested arches grow with the breath in, shrink with the breath out and rest in a hold, with the word and the count. « Respirer normalement » shows under the time left in the exercises with a hold.

**Méditer** (`medset`, `med`). 3, 5 or 10 min guided; 5, 10, 15 or 20 for the timer. Four bars show the parts in proportion. The words are on screen even with the voice on. Once dimmed, the whole screen is dark, by day too: the page, the ground behind the buttons and the tabs take the night colours. « Terminer » and « Trop fort » stay at full strength on that ground, at 4.5:1 or more. Any touch lifts the dimming.

**Journal** (`journal`, `month`). Two scales with nothing chosen at first, four tags, a note. « Enregistrer » is disabled until something is chosen, then says « Enregistré ». In « 30 jours » the figure is written in each day and the fill repeats it; an empty day is « – », never a zero.

**Acouphène** (`tinnitus`, `finder`). No profile yet: « Trouver le son que vous entendez », its three sentences and « Commencer ». The search keeps its 12 steps (7 to repeat), « Passer » on each, « Trop fort » on those that sound. In the pitch step, more bars mean higher. The result is a range, never one figure. Deleting a profile asks first, since a search cannot be redone in one touch.

**Comprendre** (`learn`, `card`, `decibels`). The evidence mark keeps its four shapes and its word. On the dial, ticks from 85 dB are longer as well as ochre. The strain, the time and the comparison are always written. The note on the unweighted level takes the place of the rule when it applies.

**Quand consulter** (`doctor`, `intro4`, `intro5`). A filled square means today, a ring means within two weeks, and each group is named. The words are the app's own. Numbers follow the country and open the dialler; they never call by themselves.

**Réglages** (`settings`, `activities`, `reminder`, `sync`, `about`). One list, each row with its live state, problems included: « Synchronisation arrêtée hier ». A tab whose activities are all off shows « Respirer et Méditer sont désactivés. » and « Réactiver ». On the lock screen the reminder says only « Brume ».

**First run** (`intro1`, `intro3`, `intro4`, `intro5`). Six pages, nothing sounds. Page 2 is privacy and page 6 the pitch, with « Plus tard » and « La régler », in the same layout. The motifs of the first page are not controls.

### The updater always offers a next step

A page in Réglages (`update`, `updateavail`, `updatedl`, `updatefail`), on the `github` flavour. The `fdroid` one has no such row.

| State | Says | Offers |
| --- | --- | --- |
| Never checked | « Version 0.9.2. Pas encore vérifié. » | Vérifier |
| Checking | « Interrogation de GitHub… », only after 400 ms | Annuler |
| Up to date | « Brume est à jour. » and when it was checked | **Vérifier**, **Retélécharger** |
| Available | « La version 0.9.3 est prête. » | Plus tard, Télécharger |
| Downloading | per cent and bar; it goes on if you leave the page | Annuler |
| Permission needed | « Autorisez Brume à installer, puis revenez. » | Plus tard, Autoriser |
| Downloaded | « Prête à installer. » Also where a dismissed Android dialog returns. | **Retélécharger**, Installer |
| Installing | « Installation… » After 60 s without an answer, back to « Downloaded ». | nothing, for 60 s at most |
| Failed, any of the eight reasons | the reason in one sentence, then « La version 0.9.2 marche toujours. » | Plus tard, **Réessayer** |

- « Retélécharger » deletes the kept file and fetches it again. The check that refuses anything not newer must accept the installed version when the person asked for it. An older one stays refused.
- « Voir les versions sur GitHub » is a row in every state.
- `update/Updates.kt` is kept identical to a shared original (`docs/updates.md`): change it there first, or list the drift.

## 10. The motifs

Fifteen sounds and the comfort sound, each one repeating cell. The noises are plain geometry, the recordings are pictures. Two tones each: the ground and the ink.

**How to draw one.** Lengths are in `u`. On a tile or a fader 1 u = 1 dp; on anything under 96 dp wide, 1 u = 0.5 dp. Never stretch a motif to fit: crop it.

1. Fill with the ground.
2. Place the first cell at the top, centred: `x = W/2 - cellW/2`, `y = 0`.
3. Repeat it both ways until past every edge, with one more cell on each side. Row `r` slides right by `(r x shift) mod cellW`. Draw rows from top to bottom: in Mer, each row covers the one above.
4. In each cell, draw the parts in order. Strokes have round caps and joins. « ground » means the part takes the ground tone; the others take the ink.

In Compose, `PathParser().parsePathString(d).toPath()` reads these paths. Keep the result in `drawWithCache`: during a drag only the clip changes. The same data is in `src/motifs.js`.

| Id | Sound | Shape | Tone | Cell | Shift | Parts |
| --- | --- | --- | --- | --- | --- | --- |
| `brown` | Brun / Brown | broad waves | o1 | 120 x 34 | 24 | stroke 17: `M0 17 Q30 1 60 17 T120 17` |
| `pink` | Rose / Pink | chevrons | o2 | 36 x 21 | 0 | stroke 5: `M0 17 L18 5 L36 17` |
| `grey` | Gris / Grey | basket weave | b2 | 48 x 48 | 0 | stroke 5.5: `M5 7 H19 M5 17 H19 M31 5 V19 M41 5 V19 M7 29 V43 M17 29 V43 M29 31 H43 M29 41 H43` |
| `white` | Blanc / White | even dots | b3 | 20 x 17 | 10 | fill: `M5.5 8.5 A4.5 4.5 0 1 1 14.5 8.5 A4.5 4.5 0 1 1 5.5 8.5 Z` |
| `rain` | Pluie / Rain | slanted dashes | b1 | 48 x 60 | 0 | stroke 5: `M12 4 L4.5 22 M34 7 L29 19 M23 37 L18 49 M47 34 L39.5 52` |
| `patio` | Pluie sur la terrasse / Rain on the patio | a drop over a ripple | b2 | 56 x 42 | 28 | stroke 5: `M28 3 V13`<br>stroke 4: `M8 27 A20 8.5 0 1 1 48 27 A20 8.5 0 1 1 8 27 Z`<br>fill: `M20 27 A8 3.2 0 1 1 36 27 A8 3.2 0 1 1 20 27 Z` |
| `storm` | Orage sous la tente / Storm in a tent | lightning bolts | o3 | 44 x 52 | 22 | fill: `M21 3 L7 27 H18 L12 47 L35 20 H23 L30 3 Z` |
| `sea` | Mer / Sea | overlapping scales | b3 | 48 x 20 | 24 | ground fill: `M0 18 A24 24 0 0 1 48 18 V42 H0 Z`<br>stroke 4: `M0 18 A24 24 0 0 1 48 18 M11 18 A13 13 0 0 1 37 18` |
| `stream` | Ruisseau / Stream | meanders round pebbles | b1 | 40 x 72 | 0 | stroke 5: `M10 0 C24 12 24 24 10 36 C-4 48 -4 60 10 72`<br>fill: `M33 18 A7 10 0 1 1 47 18 A7 10 0 1 1 33 18 Z M13 54 A7 10 0 1 1 27 54 A7 10 0 1 1 13 54 Z` |
| `wind` | Vent / Wind | lines ending in a curl | b2 | 104 x 54 | 0 | stroke 5: `M2 24 H50 C68 24 70 5 56 5 C48 5 46 13 51 16 M36 48 H82 C100 48 102 29 88 29 C80 29 78 37 83 40` |
| `fire` | Feu de cheminée / Fireplace | flames | o3 | 42 x 54 | 21 | fill: `M20 2 C22 13 35 18 35 32 C35 42 29 48 20 48 C11 48 5 42 5 33 C5 25 9 22 10 14 C14 17 15 20 15 24 C20 19 21 10 20 2 Z`<br>ground fill: `M20 28 C24 33 26 35 26 38 C26 42 23 44 20 44 C17 44 14 42 14 38 C14 35 17 32 20 28 Z` |
| `birds` | Oiseaux / Birds | wings | o2 | 46 x 34 | 23 | stroke 5: `M9 13 Q18 5 23 19 Q28 5 37 13` |
| `summer-night` | Nuit d'été / Summer night | crescent and star | b1 | 76 x 62 | 38 | fill: `M27 6 A19 19 0 1 0 43 35 A17 17 0 0 1 27 6 Z M60 4 Q61.5 14.5 72 16 Q61.5 17.5 60 28 Q58.5 17.5 48 16 Q58.5 14.5 60 4 Z M57 46 A4 4 0 1 1 65 46 A4 4 0 1 1 57 46 Z` |
| `cafe` | Café / Café | split beans | o1 | 42 x 44 | 21 | fill: `M29.6 8.7 A11 16 35 1 1 11.4 34.9 A11 16 35 1 1 29.6 8.7 Z`<br>ground stroke 3.5: `M28 11 C17 17 26 25 13 33` |
| `train` | Train de nuit / Night train | rails and sleepers | b2 | 96 x 18 | 0 | stroke 6: `M16 9 H80`<br>stroke 7: `M32 0 V18 M64 0 V18` |
| `band` | Son de confort / Comfort sound | five bars, tallest in the middle | o3 | 96 x 66 | 0 | stroke 9: `M12 27 V39 M30 18 V48 M48 7 V59 M66 18 V48 M84 27 V39` |

**Checked:** all sixteen side by side, day and night, at tile size and at 48 dp, in colour and in grey (`stills/motifs.png`, `stills/motifs-grey.png`). In grey each keeps its own shape. The nearest in subject, Pluie and Pluie sur la terrasse, are told apart by the ring. This is a judgement by eye, not a test with people. The name is always written, so a motif never carries it alone.

Short names on tiles: Terrasse, Orage, Feu, Train (Patio, Storm, Fire, Train). TalkBack says the full name.

## 11. Launcher icon

Three options in `stills/icons.png`, vectors in `icons/`. Not chosen yet; the stills use 2 as a stand-in.

1. **L'arche**: the breathing arches. The simplest, and the closest to a rainbow.
2. **La lune et l'onde**: today's moon over the Brun motif. Recommended: still recognisable as Brume, and it reads at 32 dp.
3. **Quatre motifs**: the mosaic. The most faithful to the app, the weakest when small.

Each file is the whole 108 dp square: the first `rect` is the background, the rest is the foreground. The `-mono` file is the themed layer: take the shapes, not the white `rect`.

## 12. New words

Other strings keep their present wording and keys.

| French | English |
| --- | --- |
| Sons, Souffle, Journal, Réglages | Sounds, Breath, Journal, Settings |
| Ou touchez un son, puis un autre. | Or touch a sound, then another. |
| Les 15 sons · Mélanges · Mes mélanges | All 15 sounds · Mixes · My mixes |
| En lecture | Now playing |
| Glissez dans un motif. Touchez son nom pour le timbre. | Drag inside a pattern. Touch its name for the tone. |
| Garder · Ce mélange | Keep · This mix |
| Remplacer par le son en cours | Replace with what is playing |
| « Chalet » supprimé. Annuler | “Chalet” deleted. Undo |
| Dormir et Se poser restent en tête. Ils gardent vos derniers réglages. | Sleep and Settle stay on top. They keep your last settings. |
| Aucun mélange gardé. Lancez un son, puis touchez Garder. | No mix kept yet. Start a sound, then touch Keep. |
| Jusqu'au matin · S'arrête à 07:00 | Until morning · Stops at 07:00 |
| Autre durée · Le son s'arrête à 00:27. | Another length · The sound stops at 00:27. |
| 30 jours · Touchez un jour pour l'ouvrir ou le remplir. | 30 days · Touch a day to open it or fill it in. |
| Rappel du journal · Me le rappeler · Une notification par jour, sans son | Journal reminder · Remind me · One notification a day, silent |
| Désactivé au départ. Sur l'écran verrouillé, seul le nom de Brume s'affiche. | Off to begin with. On the lock screen, only Brume's name shows. |
| Mes autres sons | My other sounds |
| Exporter le journal · Un tableau CSV, à lire ailleurs | Export the journal · A CSV table, to read elsewhere |
| Les quatre onglets restent en place. Un onglet sans activité propose de la réactiver. | The four tabs stay in place. A tab with nothing on offers to turn it back on. |
| Brume est à jour. · Vérifier · Retélécharger | Brume is up to date. · Check · Download again |
| Le téléchargement s'est arrêté. La version 0.9.2 marche toujours. Rien n'a changé. | The download stopped. Version 0.9.2 still works. Nothing has changed. |

In French, a no-break space goes before `:` and inside « », and a narrow one before `?`, `!` and `;`.

## 13. Done when

- The app's colours are those of section 2, with a unit test on its pairs.
- Every screen of section 9 has a render, day and night, French and English, at 1.0, 1.3 and 2.0, and none cuts a word.
- « Trop fort » is in reach on every screen while anything sounds, checked by a test.
- The old art, colours, font and unused strings are gone from the resources, not only from the screens.
