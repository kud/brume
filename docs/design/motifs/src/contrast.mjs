// node contrast.mjs: WCAG 2.2 ratios for every token pair the spec allows. Exits 1 when one is under its bar.
import {createRequire} from 'module';
const {TONES, UI} = createRequire(import.meta.url)('./tokens.js');
const lum = h => { const c = [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16) / 255).map(v => v <= .04045 ? v / 12.92 : ((v + .055) / 1.055) ** 2.4); return .2126 * c[0] + .7152 * c[1] + .0722 * c[2]; };
const ratio = (a, b) => { const x = lum(a), y = lum(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); };
// [name, foreground, background, bar]
const pairs = [
  ['text on ground', 'text', 'ground', 4.5], ['text on card', 'text', 'card', 4.5],
  ['muted on ground', 'muted', 'ground', 4.5], ['muted on card', 'muted', 'card', 4.5],
  ['onSolid on solid', 'onSolid', 'solid', 4.5], ['onSolid on blue', 'onSolid', 'blue', 4.5], ['onSolid on ochre', 'onSolid', 'ochre', 4.5],
  ['line on ground', 'line', 'ground', 3], ['line on card', 'line', 'card', 3],
  ['solid on card (selected against its row)', 'solid', 'card', 3],
  ['blue on ground', 'blue', 'ground', 3], ['ochre on ground', 'ochre', 'ground', 3],
  ['blue on card', 'blue', 'card', 3], ['ochre on card', 'ochre', 'card', 3], ['focus on ground', 'focus', 'ground', 3],
];
let bad = 0;
const row = (n, a, b, bar) => { if (a < bar || b < bar) bad++; console.log(`| ${n} | ${a.toFixed(2)} | ${b.toFixed(2)} | ${bar} |`); };
console.log('| Pair | Night | Day | Bar |\n| --- | --- | --- | --- |');
for (const [n, f, g, bar] of pairs) row(n, ratio(UI.night[f], UI.night[g]), ratio(UI.day[f], UI.day[g]), bar);
for (const [k, t] of Object.entries(TONES)) row(`motif ink on its ground, ${k}`, ratio(t[0], t[1]), ratio(t[2], t[3]), 3);


if (bad) { console.error(`${bad} pair(s) under the bar`); process.exit(1); }
