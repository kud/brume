// The fifteen motifs (and the comfort band), as data. Units are "u": 1 u = 1 dp on a tile, 0.5 dp on a 48 dp swatch.
// cell: [width, height] of the repeat. shift: how far each next row slides to the right, wrapped to the cell width.
// tone: a key of TONES in tokens.js.
// parts: drawn in order. sw = stroke of that width, round caps and joins; no sw = fill. ink: 1 = the motif's ink, 0 = its ground.
const MOTIFS=[
{id:'brown',fr:'Brun',en:'Brown',tone:'o1',cell:[120,34],shift:24,parts:[{sw:17,d:'M0 17 Q30 1 60 17 T120 17'}]},
{id:'pink',fr:'Rose',en:'Pink',tone:'o2',cell:[36,21],shift:0,parts:[{sw:5,d:'M0 17 L18 5 L36 17'}]},
{id:'grey',fr:'Gris',en:'Grey',tone:'b2',cell:[48,48],shift:0,parts:[{sw:5.5,d:'M5 7 H19 M5 17 H19 M31 5 V19 M41 5 V19 M7 29 V43 M17 29 V43 M29 31 H43 M29 41 H43'}]},
{id:'white',fr:'Blanc',en:'White',tone:'b3',cell:[20,17],shift:10,parts:[{d:'M5.5 8.5 A4.500 4.500 0 1 1 14.500 8.500 A4.500 4.500 0 1 1 5.500 8.500 Z'}]},
{id:'rain',fr:'Pluie',en:'Rain',tone:'b1',cell:[48,60],shift:0,parts:[{sw:5,d:'M12 4 L4.500 22 M34 7 L29 19 M23 37 L18 49 M47 34 L39.500 52'}]},
{id:'patio',fr:'Pluie sur la terrasse',en:'Rain on the patio',tone:'b2',cell:[56,42],shift:28,parts:[{sw:5,d:'M28 3 V13'},{sw:4,d:'M8 27 A20 8.500 0 1 1 48 27 A20 8.500 0 1 1 8 27 Z'},{d:'M20 27 A8 3.200 0 1 1 36 27 A8 3.200 0 1 1 20 27 Z'}]},
{id:'storm',fr:'Orage sous la tente',en:'Storm in a tent',tone:'o3',cell:[44,52],shift:22,parts:[{d:'M21 3 L7 27 H18 L12 47 L35 20 H23 L30 3 Z'}]},
{id:'sea',fr:'Mer',en:'Sea',tone:'b3',cell:[48,20],shift:24,parts:[{ink:0,d:'M0 18 A24 24 0 0 1 48 18 V42 H0 Z'},{sw:4,d:'M0 18 A24 24 0 0 1 48 18 M11 18 A13 13 0 0 1 37 18'}]},
{id:'stream',fr:'Ruisseau',en:'Stream',tone:'b1',cell:[40,72],shift:0,parts:[{sw:5,d:'M10 0 C24 12 24 24 10 36 C-4 48 -4 60 10 72'},{d:'M33 18 A7 10 0 1 1 47 18 A7 10 0 1 1 33 18 Z M13 54 A7 10 0 1 1 27 54 A7 10 0 1 1 13 54 Z'}]},
{id:'wind',fr:'Vent',en:'Wind',tone:'b2',cell:[104,54],shift:0,parts:[{sw:5,d:'M2 24 H50 C68 24 70 5 56 5 C48 5 46 13 51 16 M36 48 H82 C100 48 102 29 88 29 C80 29 78 37 83 40'}]},
{id:'fire',fr:'Feu de cheminée',short:'Feu',en:'Fireplace',tone:'o3',cell:[42,54],shift:21,parts:[{d:'M20 2 C22 13 35 18 35 32 C35 42 29 48 20 48 C11 48 5 42 5 33 C5 25 9 22 10 14 C14 17 15 20 15 24 C20 19 21 10 20 2 Z'},{ink:0,d:'M20 28 C24 33 26 35 26 38 C26 42 23 44 20 44 C17 44 14 42 14 38 C14 35 17 32 20 28 Z'}]},
{id:'birds',fr:'Oiseaux',en:'Birds',tone:'o2',cell:[46,34],shift:23,parts:[{sw:5,d:'M9 13 Q18 5 23 19 Q28 5 37 13'}]},
{id:'summer-night',fr:'Nuit d’été',en:'Summer night',tone:'b1',cell:[76,62],shift:38,parts:[{d:'M27 6 A19 19 0 1 0 43 35 A17 17 0 0 1 27 6 Z M60 4 Q61.500 14.500 72 16 Q61.500 17.500 60 28 Q58.500 17.500 48 16 Q58.500 14.500 60 4 Z M57 46 A4 4 0 1 1 65 46 A4 4 0 1 1 57 46 Z'}]},
{id:'cafe',fr:'Café',en:'Café',tone:'o1',cell:[42,44],shift:21,parts:[{d:'M29.600 8.700 A11 16 35 1 1 11.400 34.900 A11 16 35 1 1 29.600 8.700 Z'},{ink:0,sw:3.5,d:'M28 11 C17 17 26 25 13 33'}]},
{id:'train',fr:'Train de nuit',short:'Train',en:'Night train',tone:'b2',cell:[96,18],shift:0,parts:[{sw:6,d:'M16 9 H80'},{sw:7,d:'M32 0 V18 M64 0 V18'}]},
{id:'band',fr:'Son de confort',en:'Comfort sound',tone:'o3',cell:[96,66],shift:0,parts:[{sw:9,d:'M12 27 V39 M30 18 V48 M48 7 V59 M66 18 V48 M84 27 V39'}]}];
const MO=Object.fromEntries(MOTIFS.map(m=>[m.id,m]));
// origin: the first cell's top-left sits at (W/2 - cellW/2, 0) so every motif is centred across and starts at the top.
function motif(id,W,H,day,s=1,tone){const m=MO[id],t=TONES[tone||m.tone],bg=t[day?2:0],ink=t[day?3:1],[cw,ch]=m.cell;let g='';const w=W/s,h=H/s,ox=w/2-cw/2;
 for(let r=-1;r*ch<h+ch;r++){const dx=((r*m.shift)%cw+cw)%cw;let x0=ox+dx;while(x0>-cw)x0-=cw;for(let x=x0;x<w+cw;x+=cw)
  for(const p of m.parts){const c=p.ink===0?bg:ink;g+=`<path transform="translate(${+x.toFixed(2)} ${r*ch})" d="${p.d}" ${p.sw?`fill="none" stroke="${c}" stroke-width="${p.sw}" stroke-linecap="round" stroke-linejoin="round"`:`fill="${c}"`}/>`}}
 return `<svg class="pt" width="${W}" height="${H}" viewBox="0 0 ${w} ${h}" style="background:${bg}" aria-hidden="true">${g}</svg>`}
if(typeof module!='undefined')module.exports={MOTIFS,motif};
