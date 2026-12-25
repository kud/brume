// node shots.mjs [name…]: renders the screens to ../stills and fails on anything clipped, overlapping its frame or under 48 dp.
import {createRequire} from 'module';import {fileURLToPath} from 'url';import path from 'path';
const {chromium}=createRequire(process.env.PLAYWRIGHT||'/opt/node-tools/node_modules/')('playwright');
const D=path.dirname(fileURLToPath(import.meta.url)),only=process.argv.slice(2);let bad=0;
const b=await chromium.launch(),p=await b.newPage({viewport:{width:412,height:916},deviceScaleFactor:2});p.on('pageerror',e=>{bad++;console.log(String(e))});
await p.goto('file://'+D+'/index.html');await p.evaluate(()=>document.fonts.ready);const root=(w,h)=>p.evaluate(([w,h])=>{document.documentElement.style.setProperty('--w',w+'px');document.documentElement.style.setProperty('--h',h+'px');document.documentElement.style.setProperty('--s',w/412)},[w,h]);
const keys=await p.evaluate(()=>Object.keys(S)),DAYS=['home','play','sounds','breath','journal','settings','update','decibels','intro3'];
for(const k of keys)for(const day of DAYS.includes(k)?[0,1]:[0]){if(only.length&&!only.includes(k))continue;const big=k.startsWith('big');
 await p.evaluate(([k,d,b])=>one(k,d,b),[k,day,big]);await p.waitForTimeout(60);
 const o=await p.evaluate(big=>{const o=[],B=document.querySelector('.bd');if(!big&&B&&B.scrollHeight>B.clientHeight+1)o.push('body overflows by '+(B.scrollHeight-B.clientHeight));
  document.querySelectorAll('.scr *').forEach(e=>{if(e.closest('svg'))return;const r=e.getBoundingClientRect();if(r.width&&(r.right>413||r.left<-1))o.push('outside '+e.textContent.slice(0,24));if(e.scrollWidth>e.clientWidth+2&&e.clientWidth&&!e.closest('.tile')&&!e.querySelector('svg.pt,svg[viewBox="0 0 108 108"]')&&getComputedStyle(e).display!='inline')o.push('wide '+e.className+' '+e.textContent.slice(0,24))});
  document.querySelectorAll('.pl').forEach(e=>{if(e.scrollWidth>e.clientWidth+1)o.push('plate '+e.textContent)});
  document.querySelectorAll('.ch,.pill,.row,.sq,.lnk,.back').forEach(e=>{const r=e.getBoundingClientRect();if(r.height<47.5)o.push('small '+e.textContent.slice(0,20)+' '+r.height)});
  if(!big&&B){[...B.children].forEach((c,i,a)=>{const n=a[i+1];if(n&&c.scrollHeight>c.clientHeight+12&&!c.classList.contains('tile'))o.push('spills '+c.textContent.slice(0,20))})}return o},big);
 if(o.length){bad++;console.log(k,day?'day':'night',[...new Set(o)].join(' | '))}
 await p.screenshot({path:`${D}/../stills/${k}-${day?'day':'night'}.png`})}
// The same screens on a 360 x 780 dp phone: the body may scroll, nothing may be cut across.
if(!only.length){await p.setViewportSize({width:360,height:780});await root(360,780);for(const k of keys){await p.evaluate(([k,b])=>one(k,0,b),[k,k.startsWith('big')]);
 const o=await p.evaluate(()=>{const o=[];document.querySelectorAll('.scr *').forEach(e=>{if(e.closest('svg')||e.closest('.tile')&&!e.matches('.pl')||e.querySelector('svg.pt,svg[viewBox="0 0 108 108"]')||getComputedStyle(e).display=='inline')return;const r=e.getBoundingClientRect();if(r.width&&(r.right>361||r.left<-1))o.push('outside '+e.className+' '+e.textContent.slice(0,24));else if(e.clientWidth&&e.scrollWidth>e.clientWidth+2)o.push('wide '+e.className+' '+e.textContent.slice(0,24))});const B=document.querySelector('.bd');return [...new Set(o)].concat(B&&B.scrollHeight>B.clientHeight+1?['(scrolls '+(B.scrollHeight-B.clientHeight)+')']:[])});
 if(o.some(x=>x[0]!='('))bad++;if(o.length)console.log('360',k,o.join(' | '))}}
await b.close();if(bad){console.log(bad+' problem(s)');process.exit(1)}console.log('all screens fit')
