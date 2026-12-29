// node render.mjs stills <dir> t1 t2 ...   |   node render.mjs video <dir>
import {createRequire} from 'module';import fs from 'fs';import path from 'path';import {fileURLToPath} from 'url';
const {chromium}=createRequire(import.meta.url)('playwright');
const here=path.dirname(fileURLToPath(import.meta.url)),[mode,dir,...ts]=process.argv.slice(2);
fs.mkdirSync(dir,{recursive:true});
const jobs=mode==='video'?[...Array(600)].map((_,i)=>[i/30,`f${String(i).padStart(4,'0')}.jpg`]):ts.map(t=>[+t,`s${String((+t).toFixed(2)).padStart(5,'0')}.jpg`]);
const b=await chromium.launch();let n=0;
await Promise.all([...Array(4)].map(async()=>{const p=await b.newPage();p.on('pageerror',e=>{console.error(e);process.exit(1)});await p.goto('file://'+here+'/scene.html');
 while(n<jobs.length){const [t,f]=jobs[n++];const d=await p.evaluate(t=>window.frame(t),t);fs.writeFileSync(path.join(dir,f),Buffer.from(d.split(',')[1],'base64'))}}));
await b.close();
