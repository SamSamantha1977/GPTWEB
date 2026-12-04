const {test} = require('node:test');
const assert = require('node:assert/strict');
const L = require('../app/src/main/assets/guard/links.js');

test('affiche l URL HTTP complète sans transformer les schémas dangereux',()=>{
  assert.equal(L.canonical('https://example.fr/a?x=3#p','https://chatgpt.com/'),'https://example.fr/a?x=3#p');
  assert.equal(L.canonical('http://exemple.fr/s','https://chatgpt.com/'),'http://exemple.fr/s');
  assert.equal(L.canonical('javascript:alert(1)','https://chatgpt.com/'),null);
  assert.equal(L.canonical('file:///etc/passwd','https://chatgpt.com/'),null);
  assert.equal(L.canonical('data:text/plain,x','https://chatgpt.com/'),null);
});
test('les URLs relatives restent ignorées et la navigation de ChatGPT est inchangée',()=>{
  assert.equal(L.canonical('/c/123','https://chatgpt.com/'),null);
  assert.equal(L.canonical('#about','https://chatgpt.com/'),null);
  assert.equal(L.canonical('mailto:test@example.fr','https://chatgpt.com/'),null);
});
test('un lien de réponse assistant est éligible mais un menu de navigation ne l est pas',()=>{
  const a={getAttribute:n=>n==='href'?'https://example.fr/path':null,
    closest:sel=>sel===L.selector?{}:null,
    querySelector:()=>null};
  assert.equal(L.eligible(a),true);
  assert.equal(L.eligible({...a,closest:()=>null}),false);
  assert.equal(L.eligible({...a,querySelector:()=>({})}),false);
});
test('la présentation utilise le href absolu mais préserve les enfants du lien',()=>{
  const classes=new Set();
  const a={getAttribute:n=>n==='href'?'https://exemple.fr/article':null,
    closest:()=>({}),querySelector:()=>null, dataset:{},classList:{add:x=>classes.add(x)},setAttribute(){}};
  assert.equal(L.decorate(a),true);
  assert.equal(a.dataset.gptwebLinkUrl,'https://exemple.fr/article');
  assert.equal(classes.has('gptweb-link-url'),true);
  assert.equal(L.decorate(a),false);
});
test('les clics de liens sont transmis au navigateur externe sans navigation interne',()=>{
  const a={getAttribute:n=>n==='href'?'https://exemple.fr/article':null,
    closest:()=>({}),querySelector:()=>null};
  let url=null,stopped=false,prevented=false;
  const event={isTrusted:true,button:0,ctrlKey:false,metaKey:false,shiftKey:false,altKey:false,
    target:{closest:()=>a},preventDefault:()=>{prevented=true},stopImmediatePropagation:()=>{stopped=true}};
  assert.equal(L.handleClick(event,request=>{url=request.url}),true);
  assert.equal(url,'https://exemple.fr/article');
  assert.equal(prevented,true);
  assert.equal(stopped,true);
  assert.equal(L.handleClick({...event,isTrusted:false},()=>{}),false);
});

test('un paramètre INI peut désactiver le menu et le réactiver',()=>{
  const a={getAttribute:n=>n==='href'?'https://exemple.fr':null,
    closest:()=>({}),querySelector:()=>null};
  const ev={isTrusted:true,button:0,ctrlKey:false,metaKey:false,shiftKey:false,altKey:false,
    target:{closest:()=>a},preventDefault:()=>{throw new Error('interception interdite')},
    stopImmediatePropagation:()=>{throw new Error('interception interdite')}};
  L.setConfig({menu:false});
  assert.equal(L.handleClick(ev,()=>{throw new Error('aucun envoi autorisé')}),false);
  L.setConfig({menu:true});
});
test('les adresses avec identifiants visibles restent des adresses valides',()=>{
  assert.equal(L.canonical('https://example.fr/fichier.pdf?dl=1'),
    'https://example.fr/fichier.pdf?dl=1');
});

test('un lien de réponse avec icône SVG décorative reste utilisable',()=>{
  let found=null;
  const a={getAttribute:n=>n==='href'?'https://exemple.fr':null,
    closest:sel=>sel===L.selector?{}:null,
    querySelector:sel=>sel.includes('svg')?{}:null};
  assert.equal(L.eligible(a),true);
});
test('le rendu par CSS ne supprime pas le contenu originel du lien',()=>{
  const existingChildren=['Lien résumé','(icône)'];
  const anchor={getAttribute:n=>n==='href'?'https://exemple.fr/article':null,
    closest:()=>({}),querySelector:()=>null,dataset:{},
    classList:{add:()=>{}},setAttribute:()=>{},childNodes:existingChildren};
  assert.equal(L.decorate(anchor),true);
  assert.equal(anchor.childNodes,existingChildren);
});

test('CSS affiche URL complète sans remplacer l HTML et se désactive par configuration',()=>{
  let style=null;
  const anchor={getAttribute:n=>n==='href'?'https://exemple.fr':null,closest:()=>({}),
    querySelector:()=>null,dataset:{},classList:{add:()=>{}},
    setAttribute:()=>{},textContent:'Mon lien original'};
  const doc={getElementById:()=>style,createElement:()=>({}),head:{appendChild:node=>{style=node}},
    querySelectorAll:()=>[anchor],body:{},defaultView:{addEventListener:()=>{}}};
  const old=global.MutationObserver;
  global.MutationObserver=class{observe(){}};
  try{
    L.setConfig({display:true,menu:true});
    L.install(doc,()=>{});
    assert.ok(style.textContent.includes('attr(data-gptweb-link-url)'));
    assert.equal(anchor.textContent,'Mon lien original');
    assert.equal(style.media,'all');
    L.setConfig({display:false},doc);
    assert.equal(style.media,'not all');
    L.setConfig({display:true},doc);
    assert.equal(style.media,'all');
  }finally{global.MutationObserver=old}
});

test('un lien dans un bloc enrichi de réponse hors markdown est éligible',()=>{
  const rich={
    getAttribute:name=>name==='href'?'https://drive.google.com/file/d/123/view':null,
    closest:sel=>sel==='[data-message-author-role="assistant"] a[href]'?{}:null,
    querySelector:()=>null
  };
  assert.equal(L.eligible(rich),true,'le lien enrichi ne doit pas être ignoré');
});
