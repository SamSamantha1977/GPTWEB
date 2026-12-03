const {test}=require('node:test');const assert=require('node:assert/strict');
const G=require('../app/src/main/assets/guard/guard.js');
function fixture({model='6.2',effort='medium',available=true,reset=false,locked=false,targetModel='6',targetEffort='high'}={}){
  let tick=0,opened=false,view='effort',events=[];
  const val=()=>effort==='extra-high'?'3':effort==='high'?'2':effort==='medium'?'1':'0';
  function node(attrs={},children={},text='',click=()=>{}){return {attrs,textContent:text,disabled:false,isConnected:true,getClientRects:()=>[{}],getAttribute(k){return typeof attrs[k]==='function'?attrs[k]():attrs[k]??null},hasAttribute(k){return k in attrs},querySelector(s){return typeof children[s]==='function'?children[s]():children[s]||null},focus(){doc.activeElement=this},click};}
  const thumb=node({'aria-valuenow':val,'aria-valuemax':()=>targetEffort==='extra-high'?'3':'2'});
  const slider=node({}, {[G.S.thumb]:thumb});if(locked)slider.attrs['aria-disabled']='true';
  const pick=node({'aria-expanded':()=>String(opened),'data-selected-reasoning-effort':()=>effort},{[G.S.model]:()=>model==='6'&&!opened?{}:null});pick.querySelector=s=>{const m=s.match(/data-model-selection-label="gpt-([0-9-]+)-thinking"/);if(m)return !opened&&model===m[1].replace(/-/g,'.')?{}:null;return !opened&&model==='6'&&s===G.S.model?{}:null;};
  const toggle=node({}, {}, '',()=>{events.push('toggle');view='models'});
  const g62=node({}, {}, 'GPT-6.2',()=>{events.push('6.2');model='6.2'});
  const g6=node({}, {}, 'GPT-6',()=>{events.push('6');model='6';view='effort'});
  const doc={activeElement:null,querySelectorAll(s){if(s===G.S.picker)return[pick];if(s===G.S.toggle&&opened&&view==='effort')return[toggle];if(s===G.S.radio&&opened&&view==='models')return available?[g62,g6]:[g62];if(s===G.S.slider&&opened&&view==='effort')return[slider];return[];}};
  const engine=G.makeSelector(doc,{targetModel,targetEffort,timeout:500,sleep:async ms=>{tick+=ms;if(reset&&tick>1800&&effort==='high')effort='medium'},now:()=>tick,key:(e,k)=>{events.push(k);if(k==='Enter'&&e===pick){opened=true;view='effort';doc.activeElement=pick}if(k==='Escape'){opened=false;view='effort'}if(k==='ArrowRight'&&e===slider){effort=effort==='instant'?'medium':effort==='medium'?'high':'extra-high';}if(k==='ArrowLeft'&&e===slider){effort=effort==='extra-high'?'high':effort==='high'?'medium':'instant';}}});
  return{doc,engine,events,get effort(){return effort},get model(){return model},open(){opened=true;}};
}
test('Distinction GPT-6.2 High et GPT-6 High',()=>{assert.equal(fixture({model:'6.2',effort:'high'}).engine.read().state,'mismatch');assert.equal(fixture({model:'6',effort:'high'}).engine.read().state,'ok')});
test('Sélection exacte GPT-6 puis High',async()=>{const f=fixture();assert.deepEqual(await f.engine.select(),{ok:true,code:'ok'});assert.equal(f.model,'6');assert.equal(f.effort,'high');assert.deepEqual(f.events,['Enter','toggle','6','Escape','Enter','ArrowRight','Escape']);});
test('Passage 0 vers 2 borné',async()=>{const f=fixture({model:'6',effort:'instant'});assert.equal((await f.engine.select()).ok,true);assert.equal(f.events.filter(x=>x==='ArrowRight').length,2)});
test('Aucune action quand déjà conforme',async()=>{const f=fixture({model:'6',effort:'high'});assert.equal((await f.engine.select()).ok,true);assert.deepEqual(f.events,[])});
test('GPT-6 absent : pas de substitution',async()=>{const f=fixture({available:false});assert.equal((await f.engine.select()).code,'gpt6_unavailable');assert.equal(f.model,'6.2');assert.equal(f.events.includes('6.2'),false)});
test('Effort réinitialisé : échec explicite',async()=>{const f=fixture({model:'6',reset:true});assert.equal((await f.engine.select()).code,'selection_not_stable')});
test('Curseur indisponible : pas de contournement',async()=>{const f=fixture({model:'6',locked:true});assert.equal((await f.engine.select()).code,'slider_unavailable')});
test('Menu déjà ouvert : respecter interaction manuelle',async()=>{const f=fixture();f.open();assert.equal((await f.engine.select()).code,'menu_already_open');assert.deepEqual(f.events,[])});

test('Config Model=6.2 : lecture stricte quand 6.2 est choisi',()=>{
  const f=fixture({model:'6.2',effort:'high',targetModel:'6.2'});
  assert.equal(f.engine.read().state,'ok');
});
test('Config Model=6.2 : ne pas rétablir GPT-6 silencieusement',async()=>{
  const f=fixture({model:'6.2',effort:'high',targetModel:'6.2'});
  assert.equal((await f.engine.select()).ok,true);
  assert.equal(f.events.includes('6'),false);
});
test('Config Effort=Moyen : ne pas monter à High',async()=>{
  const f=fixture({model:'6',effort:'medium',targetEffort:'medium'});
  assert.equal((await f.engine.select()).ok,true);
  assert.equal(f.effort,'medium');
  assert.equal(f.events.includes('ArrowRight'),false);
});
test('Config Effort=Très élevé : réagir à une plage 0..3',async()=>{
  const f=fixture({model:'6',effort:'high',targetEffort:'extra-high'});
  assert.equal((await f.engine.select()).ok,true);
  assert.equal(f.effort,'extra-high');
});
test('Modele absent : jamais considérer 6.2 équivalent à 6',()=>{
  const f=fixture({model:'6.2',effort:'high',targetModel:'6'});
  assert.equal(f.engine.read().state,'mismatch');
});
