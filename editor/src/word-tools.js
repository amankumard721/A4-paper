import { Extension, Mark, Node } from '@tiptap/core';
import { NodeSelection, Plugin, Selection, TextSelection } from '@tiptap/pm/state';

const script=(name,tag,other)=>Mark.create({name,excludes:other,parseHTML:()=>[{tag}],renderHTML:()=>[tag,0]});
const hex=value=>/^#[0-9a-f]{6}$/i.test(value||'');
export const MAX_INDENT=8;

/** A line across the page, as thick and as coloured as asked. */
const Divider=Node.create({name:'divider',group:'block',atom:true,
  addAttributes:()=>({
    color:{default:'#334155',parseHTML:e=>e.dataset.color},
    weight:{default:1,parseHTML:e=>Number(e.dataset.weight)||1},
  }),
  parseHTML:()=>[{tag:'hr[data-divider]'}],
  renderHTML({node}){
    const color=hex(node.attrs.color)?node.attrs.color:'#334155',weight=[1,2,3].includes(node.attrs.weight)?node.attrs.weight:1;
    return ['hr',{'data-divider':'true','data-color':color,'data-weight':weight,style:`border-top:${weight}px solid ${color}`}];
  }});

const Indent=Extension.create({name:'indent',addGlobalAttributes:()=>[{types:['paragraph','heading'],attributes:{indent:{
  default:0,
  parseHTML:e=>Math.max(0,Math.min(MAX_INDENT,Number(e.dataset.indent)||0)),
  renderHTML:a=>a.indent?{'data-indent':a.indent,style:`margin-left:${a.indent*24}pt`}:{},
}}}]});

/** True where a caret can be placed directly, without adding a paragraph first. */
export const typable=node=>!!node&&(node.isTextblock||['bulletList','orderedList'].includes(node.type.name));

/** Puts the caret in the paragraph next to a block, adding that paragraph only when there is none. */
export function caretBeside(tr,from,to,before=false){
  const $edge=tr.doc.resolve(before?from:to),neighbour=before?$edge.nodeBefore:$edge.nodeAfter;
  if(typable(neighbour))return tr.setSelection(Selection.near($edge,before?-1:1));
  const at=before?from:to;
  tr.insert(at,tr.doc.type.schema.nodes.paragraph.create());
  return tr.setSelection(TextSelection.create(tr.doc,at+1));
}
export function selectedBlock(state){
  const {selection}=state;
  return selection instanceof NodeSelection&&selection.node.isBlock?selection:null;
}
/** The outermost thing worth writing around: the selected picture or line, else the table holding the caret. */
export function writeBeside(state,before){
  const block=selectedBlock(state);
  if(block)return caretBeside(state.tr,block.from,block.to,before).scrollIntoView();
  const {$from}=state.selection;
  for(let d=$from.depth;d>0;d--)if($from.node(d).type.name==='table')return caretBeside(state.tr,$from.before(d),$from.after(d),before).scrollIntoView();
  return null;
}
/** Adds a block at the caret without replacing a selected picture, then leaves the caret below it. */
export function insertBlock(state,node){
  const {tr}=state,block=selectedBlock(state);let at;
  if(block)at=block.to;
  else{
    const $pos=state.selection.$to,parent=$pos.parent;
    if(!parent.isTextblock)at=$pos.pos;
    else if(!parent.content.size&&$pos.node(-1).canReplaceWith($pos.index(-1),$pos.index(-1)+1,node.type)){tr.delete($pos.before(),$pos.after());at=$pos.before();}
    else if($pos.parentOffset===parent.content.size)at=$pos.after();
    else if($pos.parentOffset===0&&$pos.node(-1).canReplaceWith($pos.index(-1),$pos.index(-1),node.type))at=$pos.before();
    else{tr.split($pos.pos);at=$pos.pos+1;}
  }
  tr.insert(at,node);
  return caretBeside(tr,at,at+node.nodeSize).scrollIntoView();
}

/** Typing on a hardware keyboard while a picture is selected must write below it, never replace it. */
const WriteAround=Extension.create({name:'writeAround',addProseMirrorPlugins:()=>[new Plugin({props:{
  handleTextInput(view,_from,_to,text){
    if(!selectedBlock(view.state))return false;
    const tr=writeBeside(view.state,false);view.dispatch(tr.insertText(text));return true;
  },
  handleKeyDown(view,event){
    if(event.key!=='Enter'||!selectedBlock(view.state))return false;
    view.dispatch(writeBeside(view.state,false));return true;
  },
}})]});

const cases={
  upper:text=>text.toLocaleUpperCase('en'),
  lower:text=>text.toLocaleLowerCase('en'),
  title:text=>text.toLocaleLowerCase('en').replace(/(^|[\s([{“"'-])(\p{L})/gu,(_,gap,letter)=>gap+letter.toLocaleUpperCase('en')),
  sentence:text=>text.toLocaleLowerCase('en').replace(/(^\s*|[.!?।]\s+)(\p{L})/gu,(_,gap,letter)=>gap+letter.toLocaleUpperCase('en')),
};
/** Changes letters in the selection, or in the whole paragraph when nothing is selected. */
export function changeCase(state,kind){
  const convert=cases[kind];if(!convert)return null;
  let {from,to}=state.selection;const {$from,empty}=state.selection;
  if(empty){from=$from.start();to=$from.end();}
  const {tr}=state,edits=[];
  state.doc.nodesBetween(from,to,(node,pos)=>{
    if(!node.isTextblock)return;
    // The paragraph is converted as one text, so a bold half-word does not start a new word.
    const parts=[];
    node.forEach((child,offset)=>{const start=pos+1+offset;if(child.isText){const a=Math.max(from,start),b=Math.min(to,start+child.nodeSize);if(a<b)parts.push({a,b,text:child.text.slice(a-start,b-start),marks:child.marks});}});
    const all=parts.map(p=>p.text).join(''),next=convert(all);
    if(next.length!==all.length||next===all)return false;
    let at=0;for(const p of parts){edits.push({...p,text:next.slice(at,at+p.text.length)});at+=p.text.length;}
    return false;
  });
  for(const e of edits)tr.replaceWith(e.a,e.b,state.schema.text(e.text,e.marks));
  // Lengths never change, so the same selection still fits.
  tr.setSelection(state.selection.getBookmark().resolve(tr.doc));
  return edits.length?tr:null;
}
export function changeIndent(state,step){
  const {tr}=state;
  state.doc.nodesBetween(state.selection.from,state.selection.to,(node,pos)=>{
    if(!['paragraph','heading'].includes(node.type.name))return;
    const indent=Math.max(0,Math.min(MAX_INDENT,(node.attrs.indent||0)+step));
    if(indent!==node.attrs.indent)tr.setNodeMarkup(pos,null,{...node.attrs,indent});
  });
  return tr;
}
/** Copies the look of the text at the caret; applying replaces the look of the selected text. */
export const copyLook=state=>state.storedMarks||(state.selection.empty?state.selection.$from.marks():firstMarks(state));
function firstMarks(state){let marks=null;state.doc.nodesBetween(state.selection.from,state.selection.to,node=>{if(!marks&&node.isText)marks=node.marks;return !marks;});return marks||state.selection.$from.marks();}
export function applyLook(state,marks){
  const {tr}=state,{from,to}=state.selection;
  tr.removeMark(from,to);for(const mark of marks)tr.addMark(from,to,mark);
  return tr;
}
export const wordExtensions=[script('superscript','sup','subscript'),script('subscript','sub','superscript'),Divider,Indent,WriteAround];
