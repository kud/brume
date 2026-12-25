# Motion and still layouts

A tap is answered at once, and nothing on screen is ever in the way of the next one. The durations are in `ui/kit/Tokens.kt` (`Pace`), the moves in `ui/kit/Moves.kt`.

- **Nothing a tap starts lasts more than 230 ms**, and nothing waits for a move to end: a second tap retargets it from where it is. No spring, no overshoot.
- **Launch.** The system splash leaves with Brume's first frame and the page is there, taking touches. No title card, no hold.
- **Pages** slide a short way and fade, from the side they lie on; back follows the finger. The tile of what plays grows into its faders.
- **A finger leads.** Faders, sliders and the dial follow it with no delay.
- **Too loud** is silence in 20 ms; the picture catches up.
- **Reduced motion** (animator scale 0) never means nothing: each change becomes a 100 ms fade. The breathing arches keep their size and fill one at a time.

## Still layouts

- **Tiles don't move when a sound starts or stops**: the next touch must land on the sound it aims at. The room for Pause and Too loud, the line over the tiles and the two lines of the top tile are kept whatever they hold (`StillTilesTest`).
- A number that changes in place uses tabular figures (`TextStyle.tabular()`).
- One thing scrolls: the body of a page or of a sheet (`Modifier.scrolls`), when its text is taller than the screen (`OneScrollTest`). The title, the bottom bar and the tabs stay.

## Checking

- `ReachTest` walks every screen in French on two phone sizes at text sizes 1.0, 1.3 and 2.0: everything that can be touched can be brought whole onto the screen, no word is cut, and Too loud is there whenever something sounds.
- `BRUME_RENDERS=<dir> ./gradlew :app:testGithubDebugUnitTest --tests '*MotifsRenders*'` draws the same screens, day and night, in both languages, at the three sizes. `BRUME_SHOTS=<regex>` keeps some of them.
