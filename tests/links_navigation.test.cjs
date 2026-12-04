const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const src=fs.readFileSync(path.join(__dirname,"..","app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");

const excerpt=(start,end)=>{
  const from=src.indexOf(start),to=src.indexOf(end,from+start.length);
  assert.ok(from>=0&&to>from,"missing method boundary: "+start);
  return src.slice(from,to);
};
test("un clic simple ouvre directement un navigateur externe sans boite de dialogue",()=>{
  const method=excerpt("    private void offerExternalLink(String value){","    private void showLinkContextMenu(String value){");
  assert.match(method,/openBrowser\(url\);/);
  assert.doesNotMatch(method,/AlertDialog|setItems|ClipboardManager/);
  assert.match(method,/previousLinkPromptAt<1200/);
});
test("la copie d'un lien reste réservée au menu d'appui long",()=>{
  const body=excerpt("    private void showLinkContextMenu(String value){","    private void openBrowser(String url){");
  assert.match(body,/new AlertDialog\.Builder/);
  assert.match(body,/"Copier le lien"/);
  assert.match(body,/ClipboardManager/);
  const delegate=excerpt("    session.setContentDelegate(new GeckoSession.ContentDelegate(){","    session.setNavigationDelegate(new GeckoSession.NavigationDelegate(){");
  assert.match(delegate,/onContextMenu[\s\S]*showLinkContextMenu\(element\.linkUri\)/);
  assert.doesNotMatch(delegate,/onContextMenu[\s\S]*offerExternalLink\(element\.linkUri\)/);
});
test("les nouvelles fenêtres et clics vers des sites externes ouvrent le navigateur",()=>{
  const nav=excerpt("    session.setNavigationDelegate(new GeckoSession.NavigationDelegate(){","    session.setProgressDelegate(");
  assert.match(nav,/onLoadRequest[\s\S]*offerExternalLink\(url\)/);
  assert.match(nav,/onNewSession[\s\S]*offerExternalLink\(url\)/);
  const browser=excerpt("    private void openBrowser(String url){","    private void pushLinkSettings(){");
  assert.match(browser,/new Intent\(Intent\.ACTION_VIEW,Uri\.parse\(valid\)\)/);
  assert.match(browser,/Intent\.CATEGORY_BROWSABLE/);
  assert.match(browser,/startActivity\(external\)/);
});
test("Dots conserve les événements de clics de la même session GeckoView",()=>{
  const dots=excerpt("    private void confirmDots(){","    private void leaveDots(){");
  assert.match(dots,/session\.loadUri\(DOTS\)/);
  assert.doesNotMatch(dots,/new GeckoSession\(/);
  const main=excerpt("    session.setNavigationDelegate(new GeckoSession.NavigationDelegate(){","    session.setProgressDelegate(");
  assert.match(main,/onLoadRequest[\s\S]*offerExternalLink\(url\)/);
});
