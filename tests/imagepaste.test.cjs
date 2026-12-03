'use strict';
const fs=require('node:fs');
const path=require('node:path');
const vm=require('node:vm');
const assert=require('node:assert/strict');
const {test}=require('node:test');
const source=fs.readFileSync(path.join(__dirname,'..','app','src','main','assets','guard','imagepaste.js'),'utf8');

function fake({composer=true,input=true}={}){
  const events=[];
  const editor={getClientRects:()=>[1],getAttribute:()=>null,focus(){events.push('focus')},
    dispatchEvent(evt){events.push(evt.type);if(evt.type==='paste')evt.defaultPrevented=true;return true;}};
  const uploader={disabled:false,getAttribute:()=>'image/*',
    set files(files){this.attached=files;},get files(){return this.attached},
    click(){events.push('native_picker_click')},
    dispatchEvent(evt){events.push(evt.type);return true;}};
  class DataTransfer{constructor(){const files=[];this.items={add:f=>files.push(f)};this.files=files;}}
  class File{constructor(data,name,options){this.data=data;this.name=name;this.type=options.type;}}
  class ClipboardEvent{constructor(type,options){this.type=type;this.defaultPrevented=false;this.clipboardData=options.clipboardData;}}
  class Event{constructor(type,options){this.type=type;this.bubbles=options.bubbles;}}
  const ctx={
    document:{querySelectorAll:s=>s.includes('input[type="file"]')?(input?[uploader]:[]):(composer?[editor]:[])},
    DataTransfer,File,ClipboardEvent,Event,Uint8Array,atob,Date,Set
  };
  vm.runInNewContext(source,ctx);
  return {api:ctx.GPT6ImagePaste,editor,uploader,events};
}
const img=Buffer.from([137,80,78,71,13,10,26,10,0,0,0,0]);
function transfer(api,id,mime='image/png',payload=img.toString('base64')){
  api.receive({type:'image_begin',id,mime,parts:2});
  api.receive({type:'image_part',id,data:payload.slice(0,6)});
  api.receive({type:'image_part',id,data:payload.slice(6)});
  return api.receive({type:'image_end',id});
}
test('insertion comme fichier image, sans envoi du message',()=>{
  const {api,uploader,events}=fake();
  const result=transfer(api,42);
  assert.equal(result.ok,true);
  assert.equal(result.code,'ajout_declenche_via_fichier');
  assert.equal(uploader.attached.length,1);
  assert.equal(uploader.attached[0].name,'Image-presse-papiers.png');
  assert.deepEqual(events,['input','change']);
  assert.ok(!events.includes('click'));
  assert.ok(!events.includes('submit'));
});
test('collage par événement si le contrôle de fichier est absent',()=>{
  const {api,events}=fake({input:false});
  assert.equal(transfer(api,5).ok,true);
  assert.ok(events.includes('paste'));
  assert.ok(!events.includes('submit'));
});
test('ne rien insérer en absence du brouillon',()=>{
  const {api}=fake({composer:false});
  assert.equal(transfer(api,6).code,'zone_redaction_absente');
});
test('rejeter les formats non image',()=>{
  const {api}=fake();
  assert.equal(api.receive({type:'image_begin',id:10,mime:'text/html',parts:1}).code,'type_image_refuse');
});
test('rejet d un transfert incomplet',()=>{
  const {api}=fake();
  api.receive({type:'image_begin',id:3,mime:'image/png',parts:2});
  api.receive({type:'image_part',id:3,data:img.toString('base64')});
  assert.equal(api.receive({type:'image_end',id:3}).code,'transfert_incomplet');
});

test('collage par chemin natif: déclencher le vrai champ input file de la page',()=>{
  const {api,events}=fake();
  const outcome=api.requestNativePicker();
  assert.equal(outcome.ok,true);
  assert.equal(outcome.code,'selecteur_natif_demande');
  assert.deepEqual(events,['native_picker_click']);
});
test('collage par chemin natif: champ absent, echec explicite sans promesse de collage',()=>{
  const {api,events}=fake({input:false});
  assert.equal(api.requestNativePicker().code,'champ_fichier_introuvable');
  assert.deepEqual(events,[]);
});
