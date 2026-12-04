/* GPTWEB Dots : vue ordinateur à 300 % strictement locale.
 * Aucun clic sur l'interface ChatGPT, aucune écriture de stockage ni cookie.
 * Le panneau est masqué par CSS uniquement tant que l'URL est /dots.
 */
(() => {
  "use strict";
  const TAG = "gptweb-dots-view";
  const STYLE_ID = "gptweb-dots-style";
  const ZOOM = 3;

  const rules = `
html[${TAG}="active"] {
  overflow-x: hidden !important;
}
html[${TAG}="active"] body {
  overflow-x: hidden !important;
}
html[${TAG}="active"] #root {
  width: 100% !important;
  max-width: 100% !important;
  min-width: 0 !important;
}
html[${TAG}="active"] [data-app-shell-frame] {
  --app-shell-left-panel-width: 0px !important;
  --app-shell-animated-left-panel-width: 0px !important;
  --app-shell-navigation-rail-width: 0px !important;
  width: calc(100vw / ${ZOOM}) !important;
  height: calc(100dvh / ${ZOOM}) !important;
  max-width: none !important;
  min-width: 0 !important;
  zoom: ${ZOOM} !important;
}
html[${TAG}="active"] [data-app-shell-left-panel-appearance],
html[${TAG}="active"] [data-app-shell-floating-left-panel],
html[${TAG}="active"] #app-shell-sidebar {
  display: none !important;
}
html[${TAG}="active"] [data-app-shell-workspace],
html[${TAG}="active"] [data-app-shell-main-surface],
html[${TAG}="active"] [data-app-shell-main-content-layout] {
  min-width: 0 !important;
  max-width: 100% !important;
  flex: 1 1 auto !important;
}
html[${TAG}="active"] [data-app-shell-header-slot="start"],
html[${TAG}="active"] [data-app-shell-titlebar] {
  --app-shell-left-panel-width: 0px !important;
}
`;

  let previousLocation = "";
  const eligible = () => {
    try {
      const url = new URL(window.location.href);
      return url.protocol === "https:" &&
        url.hostname === "chatgpt.com" &&
        (url.pathname === "/dots" || url.pathname.startsWith("/dots/"));
    } catch (_) {
      return false;
    }
  };

  function update() {
    const html = document.documentElement;
    if (!html) return;
    previousLocation = window.location.href;
    if (!eligible()) {
      html.removeAttribute(TAG);
      const old = document.getElementById(STYLE_ID);
      if (old) old.remove();
      return;
    }
    if (!document.getElementById(STYLE_ID)) {
      const style = document.createElement("style");
      style.id = STYLE_ID;
      style.textContent = rules;
      (document.head || html).appendChild(style);
    }
    if (html.getAttribute(TAG) !== "active")
      html.setAttribute(TAG, "active");
  }
  update();
  const observer = new MutationObserver(() => {
    if (window.location.href !== previousLocation ||
        (eligible() && !document.getElementById(STYLE_ID)) ||
        (eligible() && document.documentElement.getAttribute(TAG) !== "active"))
      update();
  });
  observer.observe(document, {childList:true, subtree:true, attributes:false});
  window.addEventListener("popstate", update);
  window.addEventListener("hashchange", update);
  window.addEventListener("resize", update);
  // Les unités CSS vw/dvh recalculent sans utiliser les pixels du PC.
  if (window.visualViewport)
    window.visualViewport.addEventListener("resize", update);
})();
