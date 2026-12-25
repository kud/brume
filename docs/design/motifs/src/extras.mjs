// node extras.mjs: ../stills/icons.png, ../stills/states.png and the icon options as SVG in ../icons.
import {createRequire} from 'module';import {fileURLToPath} from 'url';import path from 'path';import fs from 'fs';
const {chromium}=createRequire(process.env.PLAYWRIGHT||'/opt/node-tools/node_modules/')('playwright');const D=path.dirname(fileURLToPath(import.meta.url));
const b=await chromium.launch(),p=await b.newPage({viewport:{width:1240,height:700},deviceScaleFactor:1.5});p.on('pageerror',e=>console.log(String(e)));
await p.goto('file://'+D+'/states.html');await p.evaluate(()=>document.fonts.ready);await p.screenshot({path:D+'/../stills/states.png',fullPage:true});
await p.setViewportSize({width:1200,height:600});await p.goto('file://'+D+'/icons.html');await p.evaluate(()=>document.fonts.ready);await p.screenshot({path:D+'/../stills/icons.png',fullPage:true});
fs.mkdirSync(D+'/../icons',{recursive:true});for(const n of [1,2,3]){for(const m of [0,1])fs.writeFileSync(`${D}/../icons/icon-${n}${m?'-mono':''}.svg`,(await p.evaluate(([n,m])=>iconSvg(n,m?{mono:'#000000',mbg:'#ffffff'}:{}),[n,m]))+'\n')}
await b.close();
