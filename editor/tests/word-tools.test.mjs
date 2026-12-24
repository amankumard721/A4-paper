import assert from 'node:assert/strict';
import {mkdir,writeFile} from 'node:fs/promises';
import {harness,settings} from './harness.mjs';
const h=await harness(),p=h.page,errors=[];p.on('pageerror',e=>errors.push(e.message));
const id='55555555-5555-5555-5555-555555555555.png';
const text=(t,marks)=>({type:'text',text:t,...(marks?{marks}:{})}),para=(...c)=>({type:'paragraph',content:c.map(x=>typeof x==='string'?text(x):x)});
const boot=(content,page=settings)=>p.evaluate(v=>window.Lekhak.boot(v),{schemaVersion:1,page,content:{type:'doc',content}});
const json=async()=>(await p.evaluate(()=>window.Lekhak.getJSON())).content;
const cmd=(n,v)=>p.evaluate(([n,v])=>window.Lekhak.command(n,v),[n,v]);
const image={type:'image',attrs:{assetId:id,width:40,align:'left'}};
const kinds=async()=>(await json()).map(n=>n.type+(n.content?':'+n.content.map(c=>c.text||'').join(''):''));
const settle=()=>p.evaluate(()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r))));
const last=()=>p.evaluate(()=>window.__messages.filter(m=>m.type==='selection').at(-1));
const add=()=>cmd('image',JSON.stringify({assetId:id}));
try{
 await p.setViewportSize({width:360,height:640});
 const png=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=200;c.height=100;const x=c.getContext('2d');x.fillStyle='#4a7';x.fillRect(0,0,200,100);return c.toDataURL().split(',')[1];});
 await p.route('**/document-assets/'+id,r=>r.fulfill({contentType:'image/png',body:Buffer.from(png,'base64')}));

 // The reported fault: after adding a picture there was nowhere to write.
 await boot([{type:'paragraph'}]);await add();await p.keyboard.type('Below');
 assert.deepEqual(await kinds(),['image','paragraph:Below']);
 await add();await p.keyboard.type('Next');
 assert.deepEqual(await kinds(),['image','paragraph:Below','image','paragraph:Next']);
 await boot([para('One two')]);await p.locator('#editor p').click({position:{x:2,y:8}});await p.keyboard.press('Home');for(let i=0;i<4;i++)await p.keyboard.press('ArrowRight');
 await add();await p.keyboard.type('X');assert.deepEqual(await kinds(),['paragraph:One ','image','paragraph:Xtwo']);
 // Going back to writing before the sheets are ready must not leave the page stuck in the preview.
 await boot([para('Quick')]);await p.evaluate(async()=>{window.Lekhak.review(true);const sheets=window.Lekhak.mode('pages');window.Lekhak.review(false);await sheets;});
 assert.equal(await p.evaluate(()=>document.body.classList.contains('pages')),false);
 await p.evaluate(()=>window.Lekhak.review(true));await p.evaluate(()=>window.Lekhak.mode('pages'));assert.ok(await p.locator('#pages').isVisible());
 await p.evaluate(()=>window.Lekhak.review(false));assert.ok(await p.locator('#editor').isVisible());
 // A selected picture survives typing, Enter, Hindi composition and another insert.
 for(const act of [()=>p.keyboard.type('a'),()=>p.keyboard.press('Enter'),add,()=>cmd('table','{"rows":2,"cols":2}'),()=>cmd('date'),()=>cmd('text','₹')]){
  await boot([image]);await p.locator('#editor img').click();await settle();await act();await settle();
  const now=await kinds();assert.equal(now[0],'image',String(act));assert.ok(now.length>=2,String(act));
 }
 // Android keyboards compose. Chrome gives a selected picture no text input, so writing starts with the button.
 await boot([image]);await p.locator('#editor img').click();await cmd('writeBelow');await settle();const c=await p.context().newCDPSession(p);await c.send('Input.imeSetComposition',{text:'न',selectionStart:1,selectionEnd:1});await c.send('Input.insertText',{text:'नमस्ते'});await settle();
 assert.deepEqual(await kinds(),['image','paragraph:नमस्ते']);
 // Taps on the empty paper below, beside and above; between two pictures.
 await boot([image]);await p.mouse.click(180,500);await p.keyboard.type('tap');assert.deepEqual(await kinds(),['image','paragraph:tap']);
 await boot([image]);await p.mouse.click(300,40);await p.keyboard.type('side');assert.deepEqual(await kinds(),['image','paragraph:side']);
 await boot([image,image]);await p.locator('#editor img').first().click();await cmd('writeBelow');await p.keyboard.type('mid');assert.deepEqual(await kinds(),['image','paragraph:mid','image']);
 await p.locator('#editor img').first().click();await cmd('writeAbove');await p.keyboard.type('top');assert.deepEqual(await kinds(),['paragraph:top','image','paragraph:mid','image']);
 await cmd('undo');await cmd('undo');assert.equal((await kinds()).filter(k=>k==='image').length,2);

 // Formatting tools.
 await boot([para('hello ',text('wor',[{type:'bold'}]),'ld. next one')]);await cmd('selectAll');
 await cmd('case','title');assert.equal((await kinds())[0],'paragraph:Hello World. Next One');
 await cmd('case','sentence');assert.equal((await kinds())[0],'paragraph:Hello world. Next one');
 await cmd('case','upper');assert.equal((await kinds())[0],'paragraph:HELLO WORLD. NEXT ONE');
 assert.ok((await json())[0].content.some(n=>n.text==='WOR'&&n.marks[0].type==='bold'));
 await cmd('indent');await cmd('indent');await cmd('outdent');assert.equal((await json())[0].attrs.indent,1);assert.equal((await last()).canOutdent,true);
 await cmd('superscript');await cmd('subscript');assert.deepEqual((await json())[0].content[0].marks.map(m=>m.type),['subscript']);
 await boot([para(text('Look',[{type:'bold'},{type:'textStyle',attrs:{color:'#ff0000'}}])),para('plain')]);
 await p.locator('#editor p').first().dblclick({position:{x:10,y:8}});await p.waitForTimeout(150);await cmd('formatPainter');assert.equal((await last()).painting,true);
 await p.locator('#editor p').nth(1).dblclick({position:{x:10,y:8}});await p.waitForTimeout(150);await cmd('formatPainter');assert.equal((await last()).painting,false);
 assert.deepEqual((await json())[1].content[0].marks.map(m=>m.type).sort(),['bold','textStyle']);
 await cmd('table','{"rows":2,"cols":2}');await cmd('cellFill','#e8f0f8');await cmd('addRowBefore');await cmd('addColumnBefore');
 const table=(await json()).find(n=>n.type==='table');assert.equal(table.content.length,3);assert.equal(table.content[0].content.length,3);

 // Everything reaches the PDF: header, footer, numbers, line, raised text.
 const page={...settings,header:'शीर्ष Header',footer:'गोपनीय',pageNumbers:true};
 await boot([para('H',text('2',[{type:'subscript'}]),'O and x',text('2',[{type:'superscript'}])),{type:'divider',attrs:{color:'#1e3a5f',weight:2}},{...para('Indented'),attrs:{indent:2}},{type:'pageBreak'},para('Second')],page);
 const r=await p.evaluate(async()=>{const r=await window.Lekhak.exportPdf();return{pages:r.pages,bytes:[...r.bytes],feet:[...document.querySelectorAll('.page-footer')].map(x=>x.innerText.replace(/\s+/g,' '))};});
 assert.equal(r.pages,2);assert.deepEqual(r.feet,['गोपनीय 1 / 2','गोपनीय 2 / 2']);
 await mkdir('../validation/word-tools',{recursive:true});await writeFile('../validation/word-tools/all.pdf',Buffer.from(r.bytes));
 assert.deepEqual(errors,[]);console.log('PASS: writing around pictures, IME, taps, case, indent, scripts, painter, tables, header/footer PDF');
}finally{await h.close();}
