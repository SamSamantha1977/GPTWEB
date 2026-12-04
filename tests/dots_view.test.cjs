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
  const doc={
    documentElement:html,
    head:{appendChild(el){elements.set(el.id,el)}},
    createElement(tag){return {tag,id:null,textContent:"",remove(){elements.delete(this.id)}}},
    getElementById(id){return elements.get(id)||null}
  };
  const listeners={};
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
