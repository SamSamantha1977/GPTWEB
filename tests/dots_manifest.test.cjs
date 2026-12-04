const test=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const root=path.join(__dirname,"..");
const manifest=JSON.parse(fs.readFileSync(path.join(root,"app","src","main","assets","guard","manifest.json"),"utf8"));
test("scripts généraux exclus du site Dots",()=>{
  const entry=manifest.content_scripts.find(x=>x.js.includes("guard.js"));
  assert.ok(entry);
  assert.deepEqual(entry.exclude_matches,["https://chatgpt.com/dots*"]);
});
test("style temporaire chargé au document_start dans la route Dots",()=>{
  const entry=manifest.content_scripts.find(x=>x.js.includes("dots.js"));
  assert.ok(entry);
  assert.deepEqual(entry.matches,["https://chatgpt.com/dots*"]);
  assert.equal(entry.run_at,"document_start");
});
test("la session ordinaire seule change temporairement de mode pendant Dots",()=>{
  const src=fs.readFileSync(path.join(root,"app","src","main","java","fr","sam","gptweb","MainActivity.java"),"utf8");
  assert.match(src,/session\.getSettings\(\)\.setUserAgentMode\(\s*GeckoSessionSettings\.USER_AGENT_MODE_DESKTOP\)/);
  assert.match(src,/session\.getSettings\(\)\.setViewportMode\(\s*GeckoSessionSettings\.VIEWPORT_MODE_DESKTOP\)/);
  assert.match(src,/session\.getSettings\(\)\.setUserAgentMode\(dotsSavedUserAgentMode\)/);
  assert.match(src,/session\.getSettings\(\)\.setViewportMode\(dotsSavedViewportMode\)/);
  assert.doesNotMatch(src,/contextId\(DOTS_CONTEXT\)/);
  assert.doesNotMatch(src,/getSharedPreferences\("preferences",MODE_PRIVATE\)\.edit\(\)[\s\S]{0,80}(?:DotsZoom|DotsDesktop)/);
});
