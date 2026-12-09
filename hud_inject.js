(function () {
  const cfg = window.__HUD_CFG__ || { darken: true, consent: true, adblock: true };

  // 1. Darken / Dark theme CSS that NEVER darkens or covers <video> elements or active video players
  function applyDarken() {
    if (!cfg.darken) return;
    if (document.getElementById("__hud_darken_style__")) return;
    const style = document.createElement("style");
    style.id = "__hud_darken_style__";
    style.textContent = `
      html, body {
        background-color: #111417 !important;
        color: #e6ecea !important;
      }
      video, video *, .video-container, .jwplayer, .vjs-tech, [class*="video-player"], [id*="video-player"] {
        filter: none !important;
        mix-blend-mode: normal !important;
      }
    `;
    (document.head || document.documentElement).appendChild(style);
  }

  // 2. Enhanced Auto-Consent (Didomi, OneTrust, Quantcast, Sourcepoint, Cookiebot, HR portals + Shadow DOM)
  const CONSENT_SELECTORS = [
    "#didomi-notice-disagree-button",
    "#didomi-notice-agree-button",
    ".didomi-continue-without-agreeing",
    "#onetrust-reject-all-handler",
    "#onetrust-accept-btn-handler",
    ".qc-cmp2-summary-buttons button[mode='secondary']",
    ".qc-cmp2-summary-buttons button[mode='primary']",
    "#CybotCookiebotDialogBodyButtonDecline",
    "#CybotCookiebotDialogBodyLevelButtonLevelOptinAllowAll",
    "button[title*='Reject']",
    "button[title*='Accept']",
    "button[aria-label*='Odbij']",
    "button[aria-label*='Prihvati']"
  ];

  const CONSENT_TEXT_REGEX = /^(odbij sve|samo nužni|prihvati sve|prihvati i zatvori|slažem se|razumijem|nastavi bez pristanka|reject all|accept all)$/i;

  const CMP_CONTAINER_SELECTORS = [
    "#didomi-host",
    "#didomi-popup",
    ".didomi-popup-backdrop",
    "#onetrust-consent-sdk",
    ".onetrust-pc-dark-filter",
    "#qc-cmp2-container",
    "#CybotCookiebotDialog",
    "#CybotCookiebotDialogBodyUnderlay",
    "[id^='sp_message_container']",
    ".fc-consent-root",
    "[class*='cookie-consent']",
    "[id*='cookie-consent']"
  ];

  function scanAndDismissConsent(root) {
    if (!cfg.consent || !root) return;

    for (const sel of CONSENT_SELECTORS) {
      const btn = root.querySelector ? root.querySelector(sel) : null;
      if (btn && typeof btn.click === "function") {
        try { btn.click(); } catch (e) {}
      }
    }

    const buttons = root.querySelectorAll ? root.querySelectorAll("button, a[role='button'], [role='button']") : [];
    for (const b of buttons) {
      const txt = (b.innerText || b.textContent || "").trim();
      if (txt && CONSENT_TEXT_REGEX.test(txt)) {
        const parentOverlay = b.closest("[id*='didomi'], [id*='onetrust'], [id*='consent'], [class*='consent'], [id*='cookie'], [class*='cookie'], [id*='cmp'], [class*='cmp'], [role='dialog']");
        if (parentOverlay) {
          try { b.click(); } catch (e) {}
        }
      }
    }

    for (const cSel of CMP_CONTAINER_SELECTORS) {
      const nodes = root.querySelectorAll ? root.querySelectorAll(cSel) : [];
      nodes.forEach(el => {
        el.style.setProperty("display", "none", "important");
        el.style.setProperty("visibility", "hidden", "important");
        el.style.setProperty("pointer-events", "none", "important");
      });
    }

    const allEls = root.querySelectorAll ? root.querySelectorAll("*") : [];
    for (const el of allEls) {
      if (el.shadowRoot) {
        scanAndDismissConsent(el.shadowRoot);
      }
    }

    if (document.documentElement) {
      document.documentElement.style.setProperty("overflow", "auto", "important");
    }
    if (document.body) {
      document.body.style.setProperty("overflow", "auto", "important");
      document.body.style.setProperty("position", "static", "important");
    }
  }

  // 3. Remove empty black overlay layer covering playing HTML5 videos (Index.hr mobile player)
  function clearVideoBlackOverlays(videoEl) {
    if (!videoEl) return;
    videoEl.style.setProperty("opacity", "1", "important");
    videoEl.style.setProperty("visibility", "visible", "important");
    videoEl.style.setProperty("display", "block", "important");
    videoEl.style.setProperty("z-index", "20", "important");
    videoEl.style.setProperty("filter", "none", "important");

    const vRect = videoEl.getBoundingClientRect();
    if (vRect.width < 40 || vRect.height < 40) return;

    let parent = videoEl.parentElement;
    let depth = 0;
    while (parent && parent !== document.body && depth < 6) {
      parent.style.setProperty("background", "transparent", "important");
      parent.style.setProperty("background-color", "transparent", "important");
      parent.style.setProperty("filter", "none", "important");

      const children = parent.children;
      for (let i = 0; i < children.length; i++) {
        const child = children[i];
        if (child === videoEl || child.contains(videoEl)) continue;
        if (child.querySelector("button, input[type='range'], .vjs-control-bar, .jw-controlbar")) {
          child.style.setProperty("z-index", "30", "important");
          continue;
        }
        const cs = window.getComputedStyle(child);
        const bg = cs.backgroundColor || "";
        const isBlackBg = bg === "rgb(0, 0, 0)" || bg === "rgba(0, 0, 0, 1)" || bg === "#000000" || bg === "black";
        const cRect = child.getBoundingClientRect();
        const coversVideo = cRect.width >= vRect.width * 0.7 && cRect.height >= vRect.height * 0.7;
        if (coversVideo && (isBlackBg || child.innerText.trim() === "")) {
          child.style.setProperty("opacity", "0", "important");
          child.style.setProperty("pointer-events", "none", "important");
          child.style.setProperty("background", "transparent", "important");
        }
      }
      parent = parent.parentElement;
      depth++;
    }

    document.querySelectorAll("div, section, aside").forEach(el => {
      if (el.contains(videoEl)) return;
      const cs = window.getComputedStyle(el);
      if (cs.position === "fixed" && Number(cs.zIndex) >= 100) {
        const bg = cs.backgroundColor || "";
        const isBlack = bg === "rgb(0, 0, 0)" || bg === "rgba(0, 0, 0, 1)";
        if (isBlack && (el.innerText || "").trim().length === 0 && !el.querySelector("video, img, iframe")) {
          el.style.setProperty("display", "none", "important");
          el.style.setProperty("pointer-events", "none", "important");
        }
      }
    });
  }

  document.addEventListener("play", function (e) {
    if (e.target && e.target.tagName === "VIDEO") {
      clearVideoBlackOverlays(e.target);
      setTimeout(() => clearVideoBlackOverlays(e.target), 150);
      setTimeout(() => clearVideoBlackOverlays(e.target), 500);
    }
  }, true);

  document.addEventListener("playing", function (e) {
    if (e.target && e.target.tagName === "VIDEO") {
      clearVideoBlackOverlays(e.target);
    }
  }, true);

  applyDarken();
  scanAndDismissConsent(document);

  let scans = 0;
  const timer = setInterval(() => {
    scanAndDismissConsent(document);
    document.querySelectorAll("video").forEach(v => {
      if (!v.paused) clearVideoBlackOverlays(v);
    });
    scans++;
    if (scans > 25) clearInterval(timer);
  }, 400);

  if (!window.__hudObserverInstalled) {
    window.__hudObserverInstalled = true;
    const obs = new MutationObserver(() => {
      if (cfg.consent) scanAndDismissConsent(document);
    });
    obs.observe(document.documentElement || document, { childList: true, subtree: true });
  }
})();
