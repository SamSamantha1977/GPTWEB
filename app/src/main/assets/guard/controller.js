/* Adaptateur GeckoView : surveillance locale, tentative bornee, aucune emission de prompt. */
(() => {
  'use strict';
  const G=globalThis.GPT6Guard;
  let config={enabled:true,block:true,retry:0,model:'6',effort:'high'};
  let engine=G.makeSelector(document,{targetModel:config.model,targetEffort:config.effort});
  let armed=true, busy=false, result='initialisation', previousRoute=location.pathname;
  let lastState='unknown', lastInteraction=Date.now(), lastAttempt=0, lastBridge=0, pendingBridge=false;
  let ready=false, conformSince=0, settingsReceived=false;
  let nativePort=null, requestId=0;
  const pendingRequests=new Map();
  function connectPort(){
    if(nativePort) return;
    const opened=browser.runtime.connectNative('gpt6guard');
    nativePort=opened;
    opened.onMessage.addListener(message=>{
      if(!message) return;
      if(message.type==='image_begin' || message.type==='image_part' || message.type==='image_end' || message.type==='image_cancel') {
        const response=globalThis.GPT6ImagePaste.receive(message);
        if(response)opened.postMessage({type:'image_result',...response});
        return;
      }
      if(message.type==='image_native_picker') {
        const response=globalThis.GPT6ImagePaste.requestNativePicker();
        opened.postMessage({
          type:'image_native_picker_result',
          id:message.id,
          ok:response.ok,
          code:response.code
        });
        return;
      }
      if(message.type==='insert_draft') {
        const response=globalThis.GPT6Draft.insertDraft(message.text);
        opened.postMessage({
          type:'draft_result',
          id:message.id,
          ok:response.ok,
          code:response.code
        });
        return;
      }
      if(message.type!=='config') return;
      const task=pendingRequests.get(message.id);
      if(!task) return;
      pendingRequests.delete(message.id);
      clearTimeout(task.timer);
      task.resolve(message);
    });
    opened.onDisconnect.addListener(()=>{
      if(nativePort===opened) nativePort=null;
      for(const task of pendingRequests.values()){
        clearTimeout(task.timer);
        task.reject(new Error('native_port_disconnected'));
      }
      pendingRequests.clear();
    });
  }
  function requestNative(payload){
    return new Promise((resolve,reject)=>{
      try {
        connectPort();
        const id=++requestId;
        const timer=setTimeout(()=>{
          pendingRequests.delete(id);
          reject(new Error('native_port_timeout'));
        },2500);
        pendingRequests.set(id,{resolve,reject,timer});
        nativePort.postMessage({...payload,id});
      }catch(error){reject(error);}
    });
  }
  const seenNewChat = e => {
    const t=e.target instanceof Element ? e.target.closest('a,button') : null;
    if (!t) return;
    const label=(t.getAttribute('aria-label')||t.textContent||'').trim();
    if (/^(Nouvelle conversation|Nouveau chat|New chat)$/i.test(label) || t.dataset.testid==='new-chat-button') {
      armed=true; ready=false;
    }
  };
  document.addEventListener('pointerdown', e => { if(e.isTrusted) lastInteraction=Date.now(); },true);
  document.addEventListener('keydown', e => { if(e.isTrusted) lastInteraction=Date.now(); },true);
  document.addEventListener('click', seenNewChat,true);
  function knownSend(e) {
    const t=e.target instanceof Element ? e.target : null;
    const b=t?.closest(G.S.send);
    if(!b || !G.enabled(b)) return false;
    const id=b.dataset.testid||'';
    const label=(b.getAttribute('aria-label')||'').toLowerCase();
    return id==='send-button' || /^(envoyer( (le|un) message)?|send( message| prompt)?)$/.test(label);
  }
  function enterSend(e) {
    return e.key==='Enter' && !e.shiftKey && !e.altKey && !e.ctrlKey && !e.metaKey && !e.isComposing &&
      e.target instanceof Element && !!e.target.closest(G.S.composer);
  }
  function notifyBlocked(e) {
    if(!config.enabled || !config.block || !G.choose(document,G.S.composer)) return;
    if(!busy && ready && G.read(document,{model:config.model,effort:config.effort}).state==='ok') return;
    e.preventDefault(); e.stopImmediatePropagation(); result='envoi_bloque'; ready=false;
    // Ne jamais rejouer un envoi : l'utilisateur clique de nouveau une fois la selection verifiee.
    void bridge(true);
  }
  document.addEventListener('click', e=>{if(knownSend(e)) notifyBlocked(e);},true);
  document.addEventListener('keydown', e=>{if(enterSend(e)) notifyBlocked(e);},true);
  document.addEventListener('submit',e=>{
    const form=e.target;
    if(form instanceof Element && form.querySelector(G.S.composer)) notifyBlocked(e);
  },true);
  async function bridge(force=false) {
    if(pendingBridge || (!force && Date.now()-lastBridge<1500)) return;
    pendingBridge=true; lastBridge=Date.now();
    try {
      const state=G.read(document,{model:config.model,effort:config.effort});
      const reply=await requestNative({
        type:'status',state:!config.enabled?'disabled':busy?'working':state.state,
        model:state.model,effort:state.effort||'',result,ready:ready&&state.state==='ok'
      });
      if(reply && typeof reply.enabled==='boolean') {
        settingsReceived=true;
        const model=/^[0-9]+(?:\.[0-9]+)?$/.test(String(reply.model||''))?String(reply.model):'6';
        const effort=['instant','medium','high','extra-high'].includes(reply.effort)?reply.effort:'high';
        if(reply.retry!==config.retry || (reply.enabled&&!config.enabled)) {
          armed=true;ready=false;result='demande_manuelle';
        }
        if(model!==config.model || effort!==config.effort) {
          armed=true;ready=false;conformSince=0;result='configuration_ini_modifiee';
          engine=G.makeSelector(document,{targetModel:model,targetEffort:effort});
        }
        config={enabled:reply.enabled,block:!!reply.block,retry:reply.retry,model,effort};
      }
    } catch(_) { result='liaison_native_non_verifiee'; }
    finally { pendingBridge=false; }
  }
  async function tick() {
    try {
      await bridge();
      const route=location.pathname;
      if(route!==previousRoute) {previousRoute=route;armed=true;ready=false;result='navigation';}
      const s=G.read(document,{model:config.model,effort:config.effort});
      if(s.state==='ok') {
        if(!conformSince) conformSince=Date.now();
        if(!busy && Date.now()-conformSince>=1000){if(!ready)result='selection_conforme';ready=true;}
      } else {conformSince=0;ready=false;}
      if(lastState==='ok' && s.state==='mismatch') {armed=true;ready=false;result='variation_detectee';}
      if(s.state==='unknown' && lastState!=='unknown') ready=false;
      lastState=s.state;
      if(!settingsReceived || !config.enabled || busy || !armed || s.state!=='mismatch' || Date.now()-lastInteraction<800 || Date.now()-lastAttempt<3000 || document.hidden) return;
      if(document.querySelector('[data-testid="stop-button"]')) return;
      if(new URL(location.href).searchParams.has('model')) {armed=false;result='url_modele_non_supportee';return;}
      armed=false;busy=true;ready=false;lastAttempt=Date.now();result='selection_en_cours';
      void bridge(true);
      const r=await engine.select();
      result=r.code;ready=r.ok;lastState=G.read(document,{model:config.model,effort:config.effort}).state;
      busy=false;void bridge(true);
    } catch(_) {busy=false;result='erreur_locale';}
    finally {setTimeout(tick,500);}
  }
  void tick();
})();
