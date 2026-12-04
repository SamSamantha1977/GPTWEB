const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const vm=require("node:vm");
const source=fs.readFileSync(path.join(__dirname,"..","app","src","main","assets","guard","dots.js"),"utf8");

function simulation(url){
  const attributes=new Map();
  const elements=new Map();
  const html={
    getAttribute:key=>attributes.get(key)||null,
    setAttribute:(key,value)=>attributes.set(key,value),
    removeAttribute:key=>attributes.delete(key)
  };
  const listeners={};
  const doc={
    documentElement:html,
    hidden:false,
    head:{appendChild(el){elements.set(el.id,el)}},
    createElement(tag){return {tag,id:null,textContent:"",remove(){elements.delete(this.id)}}},
    getElementById(id){return elements.get(id)||null},
    addEventListener(name,fn){listeners["document."+name]=fn}
  };
  let observer=null;
  const win={
    location:{href:url},
    addEventListener(name,fn){listeners[name]=fn},
    visualViewport:{addEventListener(name,fn){listeners["viewport."+name]=fn}}
  };
  const sandbox={document:doc,window:win, URL, MutationObserver:class{
    constructor(fn){observer=fn}
    observe(){}
  }};
  vm.runInNewContext(source,sandbox,{timeout:1000});
  return {html,doc,win,listeners,tick:()=>observer()};
}
test("dots : mode temporaire 300%, panneau caché et largeur dynamique",()=>{
  const x=simulation("https://chatgpt.com/dots");
  assert.equal(x.html.getAttribute("gptweb-dots-view"),"active");
  const css=x.doc.getElementById("gptweb-dots-style").textContent;
  assert.match(css,/zoom:\s*3\s*!important/);
  assert.match(css,/width:\s*calc\(100vw\s*\/\s*3\)/);
  assert.match(css,/#app-shell-sidebar/);
  assert.match(css,/data-app-shell-left-panel-appearance/);
  assert.doesNotMatch(css,/340px|51\.666/);
});
test("sortie de dots : suppression totale des styles",()=>{
  const x=simulation("https://chatgpt.com/dots/foo");
  x.win.location.href="https://chatgpt.com/c/456";
  x.listeners.popstate();
  assert.equal(x.doc.getElementById("gptweb-dots-style"),null);
  assert.equal(x.html.getAttribute("gptweb-dots-view"),null);
});
test("navigation ordinaire : aucune modification",()=>{
  const x=simulation("https://chatgpt.com/");
  assert.equal(x.doc.getElementById("gptweb-dots-style"),null);
  assert.equal(x.html.getAttribute("gptweb-dots-view"),null);
});
test("Dots introduit par navigation SPA : observer",()=>{
  const x=simulation("https://chatgpt.com/");
  x.win.location.href="https://chatgpt.com/dots";
  x.tick();
  assert.equal(x.html.getAttribute("gptweb-dots-view"),"active");
  x.win.location.href="https://chatgpt.com/";
  x.tick();
  assert.equal(x.html.getAttribute("gptweb-dots-view"),null);
});
test("isolation : aucun accès au stockage de compte dans le script",()=>{
  assert.doesNotMatch(source,/localStorage|sessionStorage|document\.cookie|\.click\(/);
});

test("Désactivation immédiate lors de pagehide, sans réapplication par l'observateur",()=>{
  const x=simulation("https://chatgpt.com/dots");
  assert.equal(x.html.getAttribute("gptweb-dots-view"),"active");
  x.listeners.pagehide();
  x.tick();
  assert.equal(x.html.getAttribute("gptweb-dots-view"),null);
  assert.equal(x.doc.getElementById("gptweb-dots-style"),null);
  x.listeners.pageshow();
  assert.equal(x.html.getAttribute("gptweb-dots-view"),"active");
});
test("Masquage de l'application : styles Dots retirés puis restaurés au retour",()=>{
  const x=simulation("https://chatgpt.com/dots");
  x.doc.hidden=true;
  x.listeners["document.visibilitychange"]();
  assert.equal(x.doc.getElementById("gptweb-dots-style"),null);
  x.doc.hidden=false;
  x.listeners["document.visibilitychange"]();
  assert.equal(x.html.getAttribute("gptweb-dots-view"),"active");
});
test("Barre GPTWEB : espace libre situé avant Bt0 et après Accueil",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  const home=src.indexOf('bar.addView(homeButton);');
  const spacer=src.indexOf('bar.addView(status,new LinearLayout.LayoutParams(0,dp(49),1));');
  const bts=src.indexOf('for(int i=0;i<MenuButtons.COUNT;i++)');
  const settings=src.indexOf('bar.addView(settingsButton);');
  assert.ok(home>=0&&spacer>home&&bts>spacer&&settings>bts);
  assert.equal(src.split('bar.addView(status,new LinearLayout.LayoutParams(0,dp(49),1));').length,2);
});
test("Dots : stockage séparé, état sauvegardé et restauré, session fermée au départ",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  assert.match(src,/contextId\(DOTS_CONTEXT\)/);
  assert.match(src,/dotsSavedFontSizeFactor=r\.getFontSizeFactor\(\)/);
  assert.match(src,/r\.setFontSizeFactor\(dotsSavedFontSizeFactor\)/);
  assert.match(src,/setUserAgentMode\(dotsSavedUserAgentMode\)/);
  assert.match(src,/setViewportMode\(dotsSavedViewportMode\)/);
  assert.match(src,/oldDots\.setActive\(false\);oldDots\.close\(\)/);
  assert.match(src,/@Override protected void onStop\(\)\{\s*if\(dotsActive\)leaveDots\(\)/);
});
