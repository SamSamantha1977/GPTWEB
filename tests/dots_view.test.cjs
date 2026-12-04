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

test("Dots : une seule session, les cookies existants sont conservés",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  assert.equal((src.match(/new GeckoSession\(/g)||[]).length,1);
  assert.doesNotMatch(src,/contextId\(DOTS_CONTEXT\)|web\.releaseSession\(\)[\s\S]*?web\.setSession\(dotsSession\)/);
  assert.match(src,/session\.getSettings\(\)\.setUserAgentMode\(\s*GeckoSessionSettings\.USER_AGENT_MODE_DESKTOP\)/);
  assert.match(src,/session\.getSettings\(\)\.setViewportMode\(\s*GeckoSessionSettings\.VIEWPORT_MODE_DESKTOP\)/);
  assert.match(src,/session\.loadUri\(DOTS\)/);
});
test("Dots : capture des paramètres réels dans des préférences privées avant le changement",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  assert.match(src,/dotsSavedFontSizeFactor=r\.getFontSizeFactor\(\)/);
  assert.match(src,/dotsSavedAutomaticFont=r\.getAutomaticFontSizeAdjustment\(\)/);
  assert.match(src,/dotsSavedUserAgentMode=session\.getSettings\(\)\.getUserAgentMode\(\)/);
  assert.match(src,/dotsSavedViewportMode=session\.getSettings\(\)\.getViewportMode\(\)/);
  assert.match(src,/getSharedPreferences\(DOTS_SNAPSHOT_FILE,MODE_PRIVATE\)\.edit\(\)/);
  assert.match(src,/\.putBoolean\("pending",true\)/);
  assert.match(src,/if\(!snapshotBeforeDots\(\)\)/);
});
test("Dots : paramètres exacts restaurés en sortie et à la reprise après crash",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  assert.match(src,/r\.setFontSizeFactor\(dotsSavedFontSizeFactor\)/);
  assert.match(src,/r\.setAutomaticFontSizeAdjustment\(dotsSavedAutomaticFont\)/);
  assert.match(src,/setUserAgentMode\(dotsSavedUserAgentMode\)/);
  assert.match(src,/setViewportMode\(dotsSavedViewportMode\)/);
  assert.match(src,/recoverDotsAfterCrash\(\);[\s\S]*?session\.open\(runtime\)/);
  assert.match(src,/getSharedPreferences\(DOTS_SNAPSHOT_FILE,MODE_PRIVATE\)/);
  assert.match(src,/@Override protected void onStop\(\)\{\s*if\(dotsActive\)leaveDots\(\)/);
  assert.match(src,/if\(leavingDots\)leaveDots\(false\)/);
  assert.match(src,/private void leaveDots\(\)\{leaveDots\(true\);\}/);
});
test("Icônes : surface tactile transparente et symbole centré sans drawable à gauche",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  const start=src.indexOf('    private void renderConfigSlot(int index){');
  const end=src.indexOf('    private void runConfiguredButton(',start);
  assert.ok(start>0 && end>start);
  const slot=src.slice(start,end);
  assert.match(slot,/new android\.graphics\.drawable\.RippleDrawable/);
  assert.match(slot,/new android\.graphics\.drawable\.ColorDrawable\(Color\.TRANSPARENT\)/);
  assert.match(slot,/b\.setGravity\(Gravity\.CENTER\)/);
  assert.match(slot,/b\.setPadding\(0,0,0,0\)/);
  assert.match(slot,/new android\.text\.style\.ImageSpan\(drawable/);
  assert.doesNotMatch(slot,/setCompoundDrawables\(drawable,null,null,null\)/);
});

test("L'arrivée différée de l'ancienne URL ne coupe pas Dots avant son chargement",()=>{
  const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  assert.match(src,/dotsReachedRoute=false;\s*try\{\s*\/\/ Même session/);
  assert.match(src,/if\(dotsActive && DotsRoute\.contains\(nextUrl\)\)dotsReachedRoute=true;/);
  assert.match(src,/boolean leavingDots=dotsActive && dotsReachedRoute &&/);
  assert.match(src,/dotsActive=false;\s*dotsReachedRoute=false;\s*boolean restored=restoreAfterDots\(\)/);
});
