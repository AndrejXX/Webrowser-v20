(function () {
  const cfg = window.__HUD_CFG__ || { chromeMode: false, darken: true, consent: true, adblock: true };
  if (cfg.chromeMode) return;

  function dismissConsent(root) {
    if (!cfg.consent || !root) return;
    const btns = root.querySelectorAll ? root.querySelectorAll("button, [role='button']") : [];
    for (const b of btns) {
      const t = (b.innerText || b.textContent || "").trim().toLowerCase();
      if (t === "odbij sve" || t === "samo nužni" || t === "reject all" || t === "prihvati sve" || t === "accept all") {
        const box = b.closest("[id*='didomi'], [id*='onetrust'], [id*='consent'], [class*='consent'], [id*='cookie'], [class*='cookie'], [role='dialog']");
        if (box) {
          try { b.click(); } catch (e) {}
        }
      }
    }
    if (root.querySelectorAll) {
      root.querySelectorAll("*").forEach(el => {
        if (el.shadowRoot) dismissConsent(el.shadowRoot);
      });
    }
    if (document.documentElement) document.documentElement.style.overflow = "";
    if (document.body) document.body.style.overflow = "";
  }

  document.addEventListener("play", function (e) {
    if (e.target && e.target.tagName === "VIDEO") {
      const v = e.target;
      v.style.opacity = "1";
      v.style.visibility = "visible";
      v.style.zIndex = "20";
      let p = v.parentElement;
      for (let i = 0; i < 5 && p && p !== document.body; i++) {
        for (const ch of p.children) {
          if (ch !== v && !ch.contains(v) && !ch.querySelector("button, input[type='range']")) {
            const cs = window.getComputedStyle(ch);
            if (cs.position === "fixed" || cs.position === "absolute") {
              const bg = cs.backgroundColor || "";
              if (bg === "rgb(0, 0, 0)" || bg === "rgba(0, 0, 0, 1)" || (ch.innerText || "").trim() === "") {
                ch.style.display = "none";
              }
            }
          }
        }
        p = p.parentElement;
      }
    }
  }, true);

  dismissConsent(document);
  setTimeout(() => dismissConsent(document), 600);
  setTimeout(() => dismissConsent(document), 1500);
})();
