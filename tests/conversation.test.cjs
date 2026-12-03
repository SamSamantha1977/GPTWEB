const test=require('node:test');
const assert=require('node:assert/strict');
const C=require('../app/src/main/assets/guard/conversation.js');
test('un titre de conversation remplace le titre générique ChatGPT',()=>{
 assert.equal(C.normalizeTitle('Panne des liens - ChatGPT'),'Panne des liens');
 assert.equal(C.normalizeTitle('ChatGPT'),'');
 assert.equal(C.titleFrom({title:'Panne des liens - ChatGPT',querySelector:()=>null,querySelectorAll:()=>[]},'/c/42'),'Panne des liens');
});
test('titre vide : conversation nouvelle ou conversation chargée',()=>{
 const d={title:'ChatGPT',querySelector:()=>null,querySelectorAll:()=>[]};
 assert.equal(C.titleFrom(d,'/c/42'),'Conversation ChatGPT');
 assert.equal(C.titleFrom(d,'/'),'Nouvelle conversation');
});
test('préférence au titre explicite présent dans la page',()=>{
 const d={title:'ChatGPT',querySelector:s=>s.includes('conversation-title')?{textContent:'Mon titre'}:null,querySelectorAll:()=>[]};
 assert.equal(C.titleFrom(d,'/c/123'),'Mon titre');
});
test('format horaire 24h du fuseau local, date et minutes',()=>{
 const date=new Date(2026,11,3,23,7,0);
 const label=C.formatLocal(date.getTime());
 assert.ok(label.includes('03/12/2026'),label);
 assert.ok(label.includes('23:07'),label);
 assert.equal(C.formatLocal(NaN),'');
});
test('horodatage d origine quand disponible',()=>{
 const t=C.timestampFrom('2026-12-03T11:42:00+01:00',null,Date.now());
 assert.equal(t.kind,'origine');
 assert.equal(t.epoch,Date.parse('2026-12-03T11:42:00+01:00'));
});
test('sinon la première observation est étiquetée vue, pas heure d envoi',()=>{
 const t=C.timestampFrom(null,null,1764770400000);
 assert.equal(t.kind,'vu');
 assert.equal(t.epoch,1764770400000);
 const old=C.timestampFrom(null,1764660000000,1764770400000);
 assert.equal(old.epoch,1764660000000);
});
test('les horodatages utilisateur et assistant sont distincts et datés',()=>{
 function mk(role,id){
  const attrs={'data-message-author-role':role,'data-message-id':id};
  return {id:'',getAttribute:k=>attrs[k]||null,setAttribute:(k,v)=>attrs[k]=v,querySelector:()=>null, attrs};
 }
 const a=mk('assistant','A12'),u=mk('user','U09');
 assert.notEqual(C.messageKey(a,'/c/123',0),C.messageKey(u,'/c/123',1));
 const v=C.stamp(a,'/c/123',0,new Date(2026,11,3,13,30).getTime());
 assert.ok(v.includes('· vu'),v);
 assert.ok(v.includes('03/12/2026'));
 assert.ok(u.attrs['data-gptweb-timestamp']===undefined);
});
test('config désactive les horodatages sans casser le titre',()=>{
 let style={textContent:'',id:'',media:''},installed=false;
 const d={title:'Réglage - ChatGPT',querySelector:()=>null,querySelectorAll:()=>[],
   getElementById:()=>installed?style:null,createElement:()=>style,head:{appendChild:()=>{installed=true}},
   body:{},documentElement:{},addEventListener:()=>{}};
 const w={location:{pathname:'/c/8'},addEventListener:()=>{},setInterval:()=>0,setTimeout:()=>0};
 const old=global.MutationObserver;global.MutationObserver=class{observe(){}};
 let messages=[];
 try{
   C.configure({showTitle:true,showTimestamps:true},d);
   C.install(d,w,msg=>messages.push(msg));
   assert.equal(messages[0].title,'Réglage');
   C.configure({showTimestamps:false},d);
   assert.equal(style.media,'not all');
 }finally{global.MutationObserver=old;C.configure({showTitle:true,showTimestamps:true})}
});
