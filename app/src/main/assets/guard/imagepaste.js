/* Reception locale d'une image Android dans le brouillon ChatGPT. Aucun envoi. */
(() => {
  'use strict';
  let transfer=null;
  const MAX_BASE64=16*1024*1024;
  const FORMATS=new Set(['image/png','image/jpeg','image/webp','image/gif']);
  const composerSelectors=[
    '[data-composer-markdown][contenteditable="true"]',
    '[contenteditable="true"][data-testid="composer-input"]',
    '[role="textbox"][contenteditable="true"]',
    'textarea[data-testid="composer-input"]'
  ];

  function composer(){
    for(const selector of composerSelectors){
      const el=[...document.querySelectorAll(selector)]
        .find(node=>node.getClientRects().length && node.getAttribute('aria-disabled')!=='true');
      if(el)return el;
    }
    return null;
  }

  function imageInput(){
    return [...document.querySelectorAll('input[type="file"]')]
      .find(node=>{
        if(node.disabled)return false;
        const accept=(node.getAttribute('accept')||'').toLowerCase();
        return accept==='' || accept.includes('image') || accept.includes('*/*');
      })||null;
  }

  // Demander au moteur Gecko son vrai FilePrompt afin d'y répondre avec
  // l'URI Android du presse-papiers. Pas d'événement synthétique de succès.
  function requestNativePicker(){
    if(!composer())return {ok:false,code:'zone_redaction_absente'};
    const input=imageInput();
    if(!input)return {ok:false,code:'champ_fichier_introuvable'};
    try{
      input.click();
      return {ok:true,code:'selecteur_natif_demande'};
    }catch(_){
      return {ok:false,code:'selecteur_natif_refuse'};
    }
  }

  function injectImage(bytes,mime){
    const target=composer();
    if(!target)return {ok:false,code:'zone_redaction_absente'};
    if(!FORMATS.has(mime))return {ok:false,code:'format_non_supporte'};
    if(typeof DataTransfer!=='function' || typeof File!=='function')
      return {ok:false,code:'api_fichiers_indisponible'};
    const filename='Image-presse-papiers'+({ 'image/jpeg':'.jpg','image/gif':'.gif','image/webp':'.webp'}[mime]||'.png');
    const blob=new File([bytes],filename,{type:mime,lastModified:Date.now()});
    const transferData=new DataTransfer();
    transferData.items.add(blob);
    const input=imageInput();
    if(input){
      try{
        input.files=transferData.files;
        input.dispatchEvent(new Event('input',{bubbles:true}));
        input.dispatchEvent(new Event('change',{bubbles:true}));
        return {ok:true,code:'ajout_declenche_via_fichier'};
      }catch(_){}
    }
    try{
      const pasted=new ClipboardEvent('paste',{bubbles:true,cancelable:true,clipboardData:transferData});
      target.focus();
      target.dispatchEvent(pasted);
      if(pasted.defaultPrevented)return {ok:true,code:'collage_intercepte_par_page'};
      return {ok:false,code:'collage_image_non_gere_par_site'};
    }catch(_){
      return {ok:false,code:'collage_image_indisponible'};
    }
  }

  function receive(message){
    if(!message||typeof message.type!=='string')return null;
    if(message.type==='image_begin'){
      if(transfer!==null)return {id:message.id,ok:false,code:'transfert_deja_en_cours'};
      if(!FORMATS.has(message.mime))return {id:message.id,ok:false,code:'type_image_refuse'};
      transfer={id:message.id,mime:message.mime,parts:[],length:0,expected:message.parts,started:Date.now()};
      return null;
    }
    if(!transfer || message.id!==transfer.id)return null;
    if(Date.now()-transfer.started>60000){
      const id=transfer.id;transfer=null;
      return {id,ok:false,code:'transfert_expire'};
    }
    if(message.type==='image_part'){
      if(typeof message.data!=='string' || message.data.length>150000 || transfer.length+message.data.length>MAX_BASE64){
        const id=transfer.id;transfer=null;
        return {id,ok:false,code:'taille_image_excessive'};
      }
      transfer.parts.push(message.data);
      transfer.length+=message.data.length;
      return null;
    }
    if(message.type==='image_end'){
      const done=transfer;
      transfer=null;
      if(done.parts.length!==done.expected)return {id:done.id,ok:false,code:'transfert_incomplet'};
      try{
        const bin=atob(done.parts.join(''));
        const bytes=new Uint8Array(bin.length);
        for(let i=0;i<bin.length;i++)bytes[i]=bin.charCodeAt(i);
        return {id:done.id,...injectImage(bytes,done.mime)};
      }catch(_){return {id:done.id,ok:false,code:'image_invalide'};}
    }
    if(message.type==='image_cancel'){transfer=null;return null;}
    return null;
  }
  globalThis.GPT6ImagePaste=Object.freeze({receive,requestNativePicker});
})();
