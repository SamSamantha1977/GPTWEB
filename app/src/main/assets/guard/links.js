/* GPTWEB : rendre visibles les liens HTTP(S) des réponses et ouvrir le navigateur externe au clic. */
(function(root,factory){
  const api=factory();
  if(typeof module==='object'&&module.exports)module.exports=api;
  else root.GPTWEBLinks=api;
})(typeof globalThis==='object'?globalThis:this,function(){
  'use strict';
  // Les liens ChatGPT ne sont pas tous dans .markdown : blocs enrichis, liens Drive, etc.
  // Restreindre aux réponses : ne pas transformer la navigation latérale ni les contrôles du site.
  const selector='[data-message-author-role="assistant"] a[href]';
  const unsafeChildren='img,video,audio,button,iframe,canvas,object,embed,input,textarea';
  const CLASS='gptweb-link-url';
  const config={display:true,menu:true};
  function canonical(href){
    if(typeof href!=='string'||href.length>8192||!/^https?:\/\//i.test(href))return null;
    try{
      const url=new URL(href);
      if(!['http:','https:'].includes(url.protocol)||!url.hostname)return null;
      return url.href;
    }catch(_){return null;}
  }
  function eligible(a){
    return !!a && typeof a.getAttribute==='function'
      && typeof a.closest==='function'
      && !!a.closest(selector)
      && !a.querySelector(unsafeChildren)
      && !!canonical(a.getAttribute('href'));
  }
  function decorate(a){
    if(!eligible(a))return false;
    const url=canonical(a.getAttribute('href'));
    if(a.dataset.gptwebLinkUrl===url)return false;
    a.dataset.gptwebLinkUrl=url;
    a.classList.add(CLASS);
    a.setAttribute('title',url);
    a.setAttribute('aria-label','Ouvrir dans le navigateur : '+url);
    return true;
  }
  // Le port natif ouvre directement le navigateur ; aucun menu modal sur clic simple.
  function handleClick(e,send){
    if(!config.menu||!e||!e.isTrusted||e.button!==0||e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return false;
    const target=e.target;
    const link=target&&typeof target.closest==='function'?target.closest('a[href]'):null;
    if(!eligible(link))return false;
    const url=canonical(link.getAttribute('href'));
    try{send({type:'external_link',url});}catch(_){return false;}
    e.preventDefault();
    e.stopImmediatePropagation();
    return true;
  }
  function install(doc,send){
    if(!doc||typeof send!=='function'||doc.getElementById('gptweb-link-style'))return;
    const style=doc.createElement('style');
    style.id='gptweb-link-style';
    // N'affecte ni les nœuds ni les libellés originaux de ChatGPT.
    style.textContent='a.'+CLASS+'{font-size:0!important;line-height:0!important;overflow-wrap:anywhere!important}'
      +'a.'+CLASS+'::after{content:attr(data-gptweb-link-url);font-size:0.875rem;line-height:1.55;'
      +'white-space:normal;overflow-wrap:anywhere;text-decoration:underline;}'
      +'a.'+CLASS+' svg{display:none!important;}'
      +'a.'+CLASS+' span{font-size:0!important;line-height:0!important;}';
    (doc.head||doc.documentElement).appendChild(style);
    style.media=config.display?'all':'not all';
    let queued=false;
    const refresh=()=>{
      queued=false;
      for(const a of doc.querySelectorAll(selector))decorate(a);
    };
    refresh();
    const observer=new MutationObserver(()=>{
      if(queued)return;
      queued=true;
      setTimeout(refresh,250);
    });
    observer.observe(doc.body||doc.documentElement,{subtree:true,childList:true,attributes:true,attributeFilter:['href']});
    const win=doc.defaultView;
    if(win)win.addEventListener('click',e=>handleClick(e,send),true);
  }
  function setConfig(next,doc){
    if(!next || typeof next!=='object')return;
    if(typeof next.display==='boolean')config.display=next.display;
    if(typeof next.menu==='boolean')config.menu=next.menu;
    if(doc&&doc.getElementById('gptweb-link-style'))
      doc.getElementById('gptweb-link-style').media=config.display?'all':'not all';
  }
  if(typeof document!=='undefined'&&typeof browser!=='undefined'
    &&browser.runtime&&typeof browser.runtime.connectNative==='function'){
    let port=null;
    function openPort(){
      if(port)return port;
      port=browser.runtime.connectNative('gptweb.links');
      port.onMessage.addListener(msg=>{
        if(msg&&msg.type==='link_config')setConfig(msg,document);
      });
      port.onDisconnect.addListener(()=>{port=null;});
      return port;
    }
    const send=request=>openPort().postMessage(request);
    install(document,send);
    try{openPort();}catch(_){port=null;}
  }
  return Object.freeze({canonical,eligible,decorate,handleClick,install,setConfig,selector});
});
