// Prints every template the Android unit test wrote to app/build/templates through the real PDF engine.
import { harness, settings } from './harness.mjs';
import { readdir, readFile, writeFile } from 'node:fs/promises';
const dir='../app/build/templates/',h=await harness(),errors=[];h.page.on('pageerror',e=>errors.push(e.message));
let failed=0;
try{
 for(const name of (await readdir(dir)).filter(n=>n.endsWith('.json')).sort()){
  const content=JSON.parse(await readFile(dir+name,'utf8'));
  await h.page.evaluate(p=>window.Lekhak.boot(p),{schemaVersion:1,page:settings,content});
  const r=await h.page.evaluate(async()=>{const r=await window.Lekhak.exportPdf();return{pages:r.pages,data:Array.from(r.bytes)};});
  await writeFile(dir+name.replace('.json','.pdf'),new Uint8Array(r.data));
  if(r.pages!==1){failed++;console.log('MORE THAN ONE PAGE',name,r.pages);}
 }
}finally{await h.close();}
console.log(JSON.stringify({failed,errors}));
if(failed||errors.length)process.exit(1);
