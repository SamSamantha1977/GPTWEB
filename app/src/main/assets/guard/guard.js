/* Noyau commun : aucune API reseau, aucune mutation des attributs HTML. */
(function(root, factory) {
  const api = factory();
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.GPT6Guard = api;
})(typeof globalThis === 'object' ? globalThis : this, function() {
  'use strict';
  const S = Object.freeze({ picker:'button[data-composer-navigation-target="reasoning"]',
    model:'[data-model-selection-label="gpt-6-thinking"]',
    toggle:'[data-model-picker-view-toggle="true"]', radio:'[role="menuitemradio"]',
    slider:'[data-reasoning-slider="true"]', thumb:'[role="slider"]',
    composer:'[data-composer-markdown][contenteditable="true"]',
    send:'button[data-testid="send-button"], button#composer-submit-button:not([data-testid="stop-button"])' });
  const visible = e => !!e && e.isConnected !== false && !!e.getClientRects().length &&
    e.getAttribute('aria-hidden') !== 'true';
  const enabled = e => visible(e) && !e.disabled && e.getAttribute('aria-disabled') !== 'true' &&
    !e.hasAttribute('data-disabled');
  const choose = (doc, selector) => [...doc.querySelectorAll(selector)].find(visible) || null;
  const picker = doc => choose(doc, S.picker);
  function target(options={}) {
    const model=String(options.model||options.targetModel||'6').trim();
    const effort=String(options.effort||options.targetEffort||'high').trim();
    return {
      model:/^[0-9]+(?:\.[0-9]+)?$/.test(model)?model:'6',
      effort:['instant','medium','high','extra-high'].includes(effort)?effort:'high'
    };
  }
  function read(doc, options={}) {
    const expected=target(options);
    const p = picker(doc);
    if (!p) return {state:'unknown', model:false, effort:null, open:false};
    const open = p.getAttribute('aria-expanded') === 'true';
    const selector='[data-model-selection-label="gpt-'+expected.model.replace(/\./g,'-')+'-thinking"]';
    const model=!!p.querySelector(selector);
    const effort=p.getAttribute('data-selected-reasoning-effort');
    return {state:open?'menu':model&&effort===expected.effort?'ok':'mismatch', model, effort, open};
  }
  const exactModel = (doc, options={}) => [...doc.querySelectorAll(S.radio)].find(e =>
    enabled(e) && e.textContent.trim() === 'GPT-'+target(options).model) || null;
  const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
  function keyboard(element, key) {
    element.focus();
    element.dispatchEvent(new KeyboardEvent('keydown', {key,code:key,bubbles:true,cancelable:true}));
  }
  function makeSelector(doc, options = {}) {
    const delay = options.sleep || sleep;
    const sendKey = options.key || keyboard;
    const timeout = options.timeout || 4000;
    const now = options.now || (() => Date.now());
    const configured=target(options);
    const current=()=>read(doc,configured);
    async function waitFor(fn, errorCode) {
      const end = now() + timeout;
      do { const v = fn(); if (v) return v; await delay(100); } while(now() < end);
      throw new Error(errorCode);
    }
    async function open() {
      const p = await waitFor(() => enabled(picker(doc)) && picker(doc),'picker_unavailable');
      if (p.getAttribute('aria-expanded') !== 'true') sendKey(p,'Enter');
      await waitFor(() => current().open,'menu_did_not_open');
    }
    async function close() {
      if (current().open) {
        sendKey(doc.activeElement || picker(doc),'Escape');
        await waitFor(() => !current().open,'menu_did_not_close');
      }
    }
    async function select() {
      const initial = doc.activeElement;
      let menuTouched = false;
      try {
        if (current().open) return {ok:false, code:'menu_already_open'};
        if (!current().model) {
          await open(); menuTouched = true;
          const toggle = await waitFor(() => enabled(choose(doc,S.toggle)) && choose(doc,S.toggle),'toggle_unavailable');
          toggle.click();
          const model = await waitFor(() => exactModel(doc,configured),configured.model==='6'?'gpt6_unavailable':'modele_configure_indisponible');
          model.click();
          await delay(400);
          await close();
          await waitFor(() => current().model,'model_not_applied');
        }
        if (current().effort !== configured.effort) {
          await open(); menuTouched = true;
          const row = await waitFor(() => enabled(choose(doc,S.slider)) && choose(doc,S.slider),'slider_unavailable');
          const requested={instant:0,medium:1,high:2,'extra-high':3}[configured.effort];
          const thumb=row.querySelector(S.thumb);
          if (!thumb) throw new Error('slider_missing');
          const min=Number(thumb.getAttribute('aria-valuemin')||0);
          const max=Number(thumb.getAttribute('aria-valuemax'));
          if (!Number.isInteger(max) || requested<min || requested>max)
            throw new Error('effort_unavailable');
          let reached=false;
          for(let i=0;i<5;i++){
            const position=Number(thumb.getAttribute('aria-valuenow'));
            if(position===requested){reached=true;break;}
            if(!Number.isInteger(position)||position<min||position>max)
              throw new Error('slider_unknown_range');
            sendKey(row,position<requested?'ArrowRight':'ArrowLeft');
            await delay(300);
          }
          if(!reached && Number(thumb.getAttribute('aria-valuenow'))!==requested)
            throw new Error('effort_not_applied');
          await close();
        }
        await delay(1000);
        if (current().state !== 'ok') return {ok:false,code:'selection_not_stable'};
        await delay(1000);
        return current().state === 'ok' ? {ok:true,code:'ok'} : {ok:false,code:'selection_not_stable'};
      } catch(e) { return {ok:false,code:String(e.message || 'error')}; }
      finally {
        if(menuTouched && current().open) { try { await close(); } catch(_) {} }
        if (menuTouched && initial && initial.isConnected && typeof initial.focus==='function') {
          try { initial.focus({preventScroll:true}); } catch(_) {}
        }
      }
    }
    return {select,read:current};
  }
  return {S,read,visible,enabled,choose,exactModel,makeSelector};
});
