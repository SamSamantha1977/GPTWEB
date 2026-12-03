/* GPTWEB : titre et horodatages locaux des deux auteurs.
   Aucun appel réseau, aucune modification du contenu des messages. */
(function(root,factory){
  const api=factory();
  if(typeof module==='object'&&module.exports)module.exports=api;
  else root.GPTWEBConversation=api;
})(typeof globalThis==='object'?globalThis:this,function(){
  'use strict';
  const ROLES='[data-message-author-role="assistant"],[data-message-author-role="user"]';
  const SETTINGS={showTitle:true,showTimestamps:true};
  const seen=new Map();
  function normalizeTitle(raw){
    if(typeof raw!=='string')return '';
    let title=raw.replace(/\s+[-–|]\s+ChatGPT\s*$/i,'').replace(/^ChatGPT\s+[-–|]\s+/i,'').trim();
    if(!title||/^(ChatGPT|Nouvelle conversation|New chat|Conversation ChatGPT)$/i.test(title))return '';
    return title.length>160?title.slice(0,157)+'…':title;
  }
  function titleFrom(doc,pathname){
    const candidates=[
      doc.querySelector?.('[data-testid="conversation-title"]')?.textContent,
      ...Array.from(doc.querySelectorAll?.('a[aria-current="page"]')||[])
        .filter(a=>a.getAttribute('href')===pathname).map(a=>a.textContent),
      doc.title
    ];
    for(const text of candidates){
      const title=normalizeTitle(text);
      if(title)return title;
    }
    return /\/c\/|\/g\/[^/]+\/c\//.test(pathname)?'Conversation ChatGPT':'Nouvelle conversation';
  }
  function formatLocal(when){
    const date=new Date(when);
    if(!Number.isFinite(date.getTime()))return '';
    return new Intl.DateTimeFormat('fr-FR',{
      year:'numeric',month:'2-digit',day:'2-digit',
      hour:'2-digit',minute:'2-digit',hour12:false
    }).format(date).replace(/\u202f|\u00a0/g,' ');
  }
  function timestampFrom(source,stored,now){
    const parsed=typeof source==='string' && /^\d{4}-\d{2}-\d{2}T/.test(source)?
      Date.parse(source):NaN;
    if(Number.isFinite(parsed))return {epoch:parsed,kind:'origine'};
    if(Number.isFinite(stored) && stored>0)return {epoch:stored,kind:'vu'};
    return {epoch:now,kind:'vu'};
  }
  function sourceDate(message){
    const own=message.querySelector?.('time[datetime]');
    return message.getAttribute?.('data-created-at') ||
      message.getAttribute?.('data-message-created-at') ||
      own?.getAttribute('datetime') || null;
  }
  function messageKey(message,route,index){
    const role=message.getAttribute('data-message-author-role')||'autre';
    const id=message.getAttribute('data-message-id') ||
      message.getAttribute('data-testid') ||
      message.id || ('position-'+index);
    return 'gptweb:observed:v1:'+route+':'+role+':'+id;
  }
  function getStored(key){
    if(seen.has(key))return seen.get(key);
    try{
      const data=localStorage.getItem(key);
      if(data){const parsed=Number(data);if(Number.isFinite(parsed)){seen.set(key,parsed);return parsed;}}
    }catch(_){}
    return 0;
  }
  function store(key,epoch){
    seen.set(key,epoch);
    try{localStorage.setItem(key,String(epoch));}catch(_){}
  }
  function stamp(message,route,index,now){
    const key=messageKey(message,route,index);
    const previous=getStored(key);
    const when=timestampFrom(sourceDate(message),previous,now);
    if(!previous)store(key,when.epoch);
    const label=formatLocal(when.epoch)+(when.kind==='vu'?' · vu':'');
    if(message.getAttribute('data-gptweb-timestamp')!==label){
      message.setAttribute('data-gptweb-timestamp',label);
      message.setAttribute('data-gptweb-timestamp-origin',
        when.kind==='origine'?'horodatage de la page':'première observation sur ce smartphone');
    }
    return label;
  }
  function install(doc,win,send){
    if(!doc||!win||typeof send!=='function'||doc.getElementById('gptweb-conversation-style'))return;
    const style=doc.createElement('style');style.id='gptweb-conversation-style';
    style.textContent=ROLES+
      '{position:relative;}'+
      '[data-message-author-role][data-gptweb-timestamp]::before{'+
      'content:attr(data-gptweb-timestamp);display:block;text-align:right;'+
      'font-size:11px;line-height:1.55;opacity:.65;margin:1px 5px 5px;'+
      'font-variant-numeric:tabular-nums;white-space:nowrap;}';
    (doc.head||doc.documentElement).appendChild(style);
    let lastTitle='',lastRoute='',scheduled=false;
    const refresh=()=>{
      scheduled=false;
      const route=win.location?.pathname||'/';
      if(route!==lastRoute){lastTitle='';lastRoute=route;}
      const title=titleFrom(doc,route);
      if(SETTINGS.showTitle && title!==lastTitle){
        lastTitle=title;send({type:'conversation_state',title,route});
      }
      style.media=SETTINGS.showTimestamps?'all':'not all';
      if(!SETTINGS.showTimestamps)return;
      const now=Date.now();
      Array.from(doc.querySelectorAll(ROLES)).forEach((m,i)=>stamp(m,route,i,now));
    };
    const queue=()=>{
      if(scheduled)return;scheduled=true;
      win.setTimeout(refresh,170);
    };
    const observer=new MutationObserver(queue);
    observer.observe(doc.body||doc.documentElement,{subtree:true,childList:true});
    win.addEventListener('popstate',queue);
    doc.addEventListener('visibilitychange',queue);
    win.setInterval(queue,2300);
    refresh();
    return {refresh,style};
  }
  function configure(settings,doc){
    if(settings&&typeof settings.showTitle==='boolean')SETTINGS.showTitle=settings.showTitle;
    if(settings&&typeof settings.showTimestamps==='boolean')SETTINGS.showTimestamps=settings.showTimestamps;
    if(doc&&doc.getElementById('gptweb-conversation-style'))
      doc.getElementById('gptweb-conversation-style').media=SETTINGS.showTimestamps?'all':'not all';
  }
  if(typeof document!=='undefined'&&typeof window!=='undefined'&&typeof browser!=='undefined'&&browser.runtime){
    let port=null;
    const connect=()=>{
      if(port)return port;
      port=browser.runtime.connectNative('gptweb.conversation');
      port.onMessage.addListener(msg=>{
        if(msg?.type==='conversation_config')configure(msg,document);
      });
      port.onDisconnect.addListener(()=>{port=null;});
      return port;
    };
    install(document,window,data=>{
      try{connect().postMessage(data);}catch(_){}
    });
  }
  return Object.freeze({normalizeTitle,titleFrom,formatLocal,timestampFrom,messageKey,stamp,install,configure});
});
