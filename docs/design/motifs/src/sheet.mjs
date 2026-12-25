// node sheet.mjs: the motif sheet, in colour and in grey (stills/motifs*.png)
import {createRequire} from 'module';import {fileURLToPath} from 'url';import path from 'path';
const {chromium}=createRequire(process.env.PLAYWRIGHT||'/opt/node-tools/node_modules/')('playwright');
const D=path.dirname(fileURLToPath(import.meta.url));const b=await chromium.launch();const p=await b.newPage({viewport:{width:1000,height:600},deviceScaleFactor:1.6});
await p.goto('file://'+D+'/sheet.html');await p.evaluate(()=>document.fonts.ready);await p.screenshot({path:D+'/../stills/motifs.png',fullPage:true});
await p.evaluate(()=>document.body.style.filter='grayscale(1)');await p.screenshot({path:D+'/../stills/motifs-grey.png',fullPage:true});await b.close();
