(function () {
  const cfg = window.__HUD_CFG__ || { chromeMode: false, darken: true, consent: true, adblock: true };

  // FIX #2: If Default Chrome Mode is active for this site, clean up any previous HUD styles and exit immediately!
  if (cfg.chromeMode) {
    const oldStyle = document.getElementById("__hud_darken_style__");
    if (oldStyle) oldStyle.remove();
    const oldConsent = document.getElementById("__hud_consent_style__");
    if (oldConsent) oldConsent.remove();
    return;
  }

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
      /* Keep HTML5 video and video containers 100% transparent/natural so no black layer covers playback */
      video, video *, .video-container, .jwplayer, .vjs-tech, [class*="video-player"], [id*="video-player"] {
        filter: none !important;
        mix-blend-mode: normal !important;
      }
    `;
    (document.head || document.documentElement).appendChild(style);
  }

  // 2. Aggressive CMP / Cookie Consent Auto-Dismisser (supports Didomi, OneTrust, Quantcast, Sourcepoint, Cookiebot, HR portals & Shadow DOM)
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

    // Try clicking standard CMP reject/accept buttons first
    for (const sel of CONSENT_SELECTORS) {
      const btn = root.querySelector ? root.querySelector(sel) : null;
      if (btn && typeof btn.click === "function") {
        try { btn.click(); } catch (e) {}
      }
    }

    // Match Croatian/EU button labels inside consent dialogs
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

    // Hide stubborn CMP containers & backdrops if they remain open
    for (const cSel of CMP_CONTAINER_SELECTORS) {
      const nodes = root.querySelectorAll ? root.querySelectorAll(cSel) : [];
      nodes.forEach(el => {
        el.style.setProperty("display", "none", "important");
        el.style.setProperty("visibility", "hidden", "important");
        el.style.setProperty("pointer-events", "none", "important");
      });
    }

    // Traverse open Shadow DOM roots
    const allEls = root.querySelectorAll ? root.querySelectorAll("*") : [];
    for (const el of allEls) {
      if (el.shadowRoot) {
        scanAndDismissConsent(el.shadowRoot);
      }
    }

    // Restore page scrolling if CMP locked body/html overflow
    if (document.documentElement) {
      document.documentElement.style.setProperty("overflow", "auto", "important");
    }
    if (document.body) {
      document.body.style.setProperty("overflow", "auto", "important");
      document.body.style.setProperty("position", "static", "important");
    }
  }

  // 3. FIX #4: Prevent empty black overlay layer from covering playing HTML5 videos (e.g. Index.hr mobile player)
  function clearVideoBlackOverlays(videoEl) {
    if (!videoEl) return;
    videoEl.style.setProperty("opacity", "1", "important");
    videoEl.style.setProperty("visibility", "visible", "important");
    videoEl.style.setProperty("display", "block", "important");
    videoEl.style.setProperty("z-index", "20", "important");
    videoEl.style.setProperty("filter", "none", "important");

    const vRect = videoEl.getBoundingClientRect();
    if (vRect.width < 40 || vRect.height < 40) return;

    // Walk up player containers and clear opaque black cover overlays sitting on top of the video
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
        // Skip actual player control bars with buttons/sliders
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

    // Also check any stray fixed full-screen empty black layer created on play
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
