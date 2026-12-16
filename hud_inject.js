// Web Browser v100.0
(function() {
  if (window.__hudInjected) {
    if (typeof window.__hudOnCommitVisible === 'function') {
      window.__hudOnCommitVisible();
    } else if (typeof window.__hudRefreshDark === 'function') {
      window.__hudRefreshDark();
    }
    return;
  }
  window.__hudInjected = true;

  const isBuiltinHomeFile = (location.protocol === 'file:' && /home\.html$/i.test(location.pathname || ''));
  if (location.protocol === 'file:' && !isBuiltinHomeFile) return;

  const isSubFrame = (function() {
    try { return window.self !== window.top; } catch (e) { return true; }
  })();

  if (isSubFrame && typeof document.open === 'function' && !document.open.__hudWrapped) {
    const origDocOpen = document.open;
    document.open = function() {
      const res = origDocOpen.apply(this, arguments);
      setTimeout(function() {
        try {
          if (typeof window.__hudRefreshDark === 'function') window.__hudRefreshDark();
        } catch (e) {}
      }, 20);
      return res;
    };
    document.open.__hudWrapped = true;
  }

  const __hudIsStrictAntiTaintHost = /(^|\.)index\.hr$/i.test(location.hostname || '');

  // Capture Shadow DOM roots (including closed shadow roots used by poll/widget applets)
  const __hudShadowRoots = new WeakMap();
  try {
    if (!__hudIsStrictAntiTaintHost && Element.prototype.attachShadow && !Element.prototype.attachShadow.__hudWrapped) {
      const origAttachShadow = Element.prototype.attachShadow;
      Element.prototype.attachShadow = function(init) {
        const sr = origAttachShadow.apply(this, arguments);
        try {
          __hudShadowRoots.set(this, sr);
          if (typeof window.__hudEnqueueShadow === 'function') {
            setTimeout(function() { window.__hudEnqueueShadow(sr); }, 30);
          }
        } catch (e) {}
        return sr;
      };
      Element.prototype.attachShadow.__hudWrapped = true;
    }
  } catch (e) {}

  // Track Web Audio API contexts so players routing audio via AudioContext never stay suspended
  const __hudAudioContexts = [];
  try {
    const OrigAC = window.AudioContext || window.webkitAudioContext;
    if (!__hudIsStrictAntiTaintHost && OrigAC && !OrigAC.__hudWrapped) {
      const WrappedAC = function() {
        const ctx = new OrigAC(...arguments);
        __hudAudioContexts.push(ctx);
        return ctx;
      };
      WrappedAC.prototype = OrigAC.prototype;
      WrappedAC.__hudWrapped = true;
      if (window.AudioContext) window.AudioContext = WrappedAC;
      if (window.webkitAudioContext) window.webkitAudioContext = WrappedAC;
    }
  } catch (e) {}

  function __hudResumeAudioContexts() {
    for (let i = 0; i < __hudAudioContexts.length; i++) {
      try {
        if (__hudAudioContexts[i] && __hudAudioContexts[i].state === 'suspended') {
          __hudAudioContexts[i].resume();
        }
      } catch (e) {}
    }
  }

  // Real-time Network Video Stream Sniffer (works in top frame AND cross-origin video iframes!)
  const __hudDetectedVideoUrls = new Set();
  const VIDEO_STREAM_URL_RE = /\.(mp4|m3u8|webm|mov|m4v)(\?|#|$)/i;
  const VIDEO_NOISE_RE = /(doubleclick\.net|googlesyndication\.com|googleadservices\.com|analytics|pixel|beacon|vast|vmap|ima3)/i;

  function __hudReportVideoUrl(rawUrl) {
    if (!rawUrl || typeof rawUrl !== 'string') return;
    const u = rawUrl.trim();
    if (!/^https?:\/\//i.test(u)) return;
    if (VIDEO_NOISE_RE.test(u)) return;
    if (!VIDEO_STREAM_URL_RE.test(u) && u.indexOf('/manifest') === -1 && u.indexOf('playlist.m3u8') === -1) return;
    if (__hudDetectedVideoUrls.has(u)) return;
    __hudDetectedVideoUrls.add(u);
    try {
      if (window.HudBridge && typeof window.HudBridge.reportDetectedVideo === 'function') {
        window.HudBridge.reportDetectedVideo(u);
      }
    } catch (e) {}
  }

  try {
    if (!__hudIsStrictAntiTaintHost && typeof window.fetch === 'function' && !window.fetch.__hudWrapped) {
      const origFetch = window.fetch;
      window.fetch = function(input, init) {
        try {
          const reqUrl = typeof input === 'string' ? input : (input && input.url ? input.url : '');
          if (reqUrl) __hudReportVideoUrl(new URL(reqUrl, location.href).href);
        } catch (e) {}
        return origFetch.apply(this, arguments);
      };
      window.fetch.__hudWrapped = true;
    }
    if (!__hudIsStrictAntiTaintHost && window.XMLHttpRequest && !window.XMLHttpRequest.prototype.open.__hudWrapped) {
      const origOpen = window.XMLHttpRequest.prototype.open;
      window.XMLHttpRequest.prototype.open = function(method, url) {
        try {
          if (typeof url === 'string' && url) {
            __hudReportVideoUrl(new URL(url, location.href).href);
          }
        } catch (e) {}
        return origOpen.apply(this, arguments);
      };
      window.XMLHttpRequest.prototype.open.__hudWrapped = true;
    }
  } catch (e) {}

  const host = (location.hostname || '').replace(/^www\./, '');
  const isInternal = location.protocol === 'file:' || (!host && !isSubFrame);
  const isGitHubHost = /(^|\.)github\.com$/i.test(location.hostname || '');
  if (isGitHubHost) return;

  function getConfig() {
    try {
      if (window.HudBridge && typeof window.HudBridge.getConfig === 'function') {
        return JSON.parse(window.HudBridge.getConfig(host));
      }
    } catch (e) {}
    return {
      cookieKiller: true,
      forceDark: true,
      forceDarkSmart: true,
      darkBgStyle: 'gray',
      desktopMode: false,
      backgroundPlay: true,
      blockEmbeds: false,
      targetLang: 'hr',
      blockedSelectors: [],
      darkRules: [],
      adFilterCss: [],
      stylusCss: '',
      clearUrlsEnabled: true,
      consentMaticEnabled: true,
      consentMaticMode: 'reject',
      adblockEnabled: true,
      youtubeAdSkipEnabled: true,
      hideGoogleAi: true,
      pinchZoomEnabled: true,
      videoAutoplay: false,
      fullArticleImages: false,
      embedTwitter: false,
      embedInstagram: false,
      embedFacebook: false,
      embedTiktok: false
    };
  }

  const cfg = getConfig();
  if (cfg && cfg.legacyChromium && !isInternal) {
    return;
  }

  // ---------------------------------------------------------------------------
  // 1. BACKGROUND PLAY
  // ---------------------------------------------------------------------------
  if (cfg.backgroundPlay && !isInternal && !isSubFrame) {
    try {
      Object.defineProperty(document, 'hidden', { get: () => false, configurable: true });
      Object.defineProperty(document, 'visibilityState', { get: () => 'visible', configurable: true });
      document.addEventListener('visibilitychange', function(e) {
        e.stopImmediatePropagation();
      }, true);
    } catch (e) {}
  }

  // ---------------------------------------------------------------------------
  // 1b. TRUE DESKTOP MODE VIEWPORT & PLATFORM SPOOFING
  // ---------------------------------------------------------------------------
  if (cfg.desktopMode && !isInternal && !isSubFrame) {
    try {
      Object.defineProperty(navigator, 'platform', { get: () => 'Win32', configurable: true });
      Object.defineProperty(navigator, 'maxTouchPoints', { get: () => 0, configurable: true });
    } catch (e) {}

    function enforceDesktopViewport() {
      try {
        const metas = document.querySelectorAll('meta[name="viewport"]');
        const contentVal = 'width=1180, initial-scale=0.35, maximum-scale=5.0, user-scalable=yes';
        if (metas.length > 0) {
          metas.forEach(m => m.setAttribute('content', contentVal));
        } else if (document.head) {
          const m = document.createElement('meta');
          m.name = 'viewport';
          m.content = contentVal;
          document.head.appendChild(m);
        }
      } catch (e) {}
    }
    enforceDesktopViewport();
    document.addEventListener('DOMContentLoaded', enforceDesktopViewport, { once: true });
    setTimeout(enforceDesktopViewport, 400);
  }

  // ---------------------------------------------------------------------------
  // 1c. GLOBAL PINCH-TO-ZOOM UNLOCKER (OVERRIDES user-scalable=no / maximum-scale=1)
  // ---------------------------------------------------------------------------
  let hudPinchZoomEnabled = (cfg.pinchZoomEnabled !== false) && !isInternal && !isSubFrame;
  let viewportZoomObserver = null;

  function unlockViewportPinchZoom() {
    if (!hudPinchZoomEnabled || cfg.desktopMode || isInternal || isSubFrame) return;
    try {
      const metas = document.querySelectorAll('meta[name="viewport"]');
      metas.forEach(function(m) {
        const cur = m.getAttribute('content') || '';
        if (!m.hasAttribute('data-hud-orig-vp')) {
          m.setAttribute('data-hud-orig-vp', cur);
        }
        let next = cur
          .replace(/user-scalable\s*=\s*(no|0|false)/gi, 'user-scalable=yes')
          .replace(/maximum-scale\s*=\s*[0-9.]+/gi, 'maximum-scale=5.0');
        if (!/user-scalable/i.test(next)) {
          next = next ? (next + ', user-scalable=yes') : 'width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes';
        }
        if (!/maximum-scale/i.test(next)) {
          next += ', maximum-scale=5.0';
        }
        if (next !== cur) {
          m.setAttribute('content', next);
        }
      });
    } catch (e) {}
  }

  function restoreViewportPinchZoom() {
    try {
      document.querySelectorAll('meta[name="viewport"][data-hud-orig-vp]').forEach(function(m) {
        const orig = m.getAttribute('data-hud-orig-vp');
        if (orig !== null) m.setAttribute('content', orig);
        m.removeAttribute('data-hud-orig-vp');
      });
    } catch (e) {}
  }

  window.__hudSetPinchZoom = function(enabled) {
    hudPinchZoomEnabled = Boolean(enabled) && !isInternal && !isSubFrame;
    if (hudPinchZoomEnabled) {
      unlockViewportPinchZoom();
      if (!viewportZoomObserver && document.head) {
        viewportZoomObserver = new MutationObserver(unlockViewportPinchZoom);
        viewportZoomObserver.observe(document.head, { childList: true, subtree: true, attributes: true, attributeFilter: ['content'] });
      }
    } else {
      if (viewportZoomObserver) {
        viewportZoomObserver.disconnect();
        viewportZoomObserver = null;
      }
      restoreViewportPinchZoom();
    }
  };

  if (hudPinchZoomEnabled && !cfg.desktopMode) {
    unlockViewportPinchZoom();
    document.addEventListener('DOMContentLoaded', function() {
      unlockViewportPinchZoom();
      if (!viewportZoomObserver && document.head) {
        viewportZoomObserver = new MutationObserver(unlockViewportPinchZoom);
        viewportZoomObserver.observe(document.head, { childList: true, subtree: true, attributes: true, attributeFilter: ['content'] });
      }
    }, { once: true });
    window.addEventListener('load', unlockViewportPinchZoom, { once: true });
  }

  // ---------------------------------------------------------------------------
  // 2. CUSTOM BLOCKED ELEMENTS + AD FILTER COSMETIC CSS (PER-DOMAIN)
  // ---------------------------------------------------------------------------
  function applyBlockedSelectors(selectors) {
    let st = document.getElementById('__hud_block_style');
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_block_style';
      (document.head || document.documentElement).appendChild(st);
    }
    if (!Array.isArray(selectors) || selectors.length === 0) {
      st.textContent = '';
      return;
    }
    const rules = selectors
      .filter(s => typeof s === 'string' && s.trim().length > 0)
      .map(s => s + ' { display: none !important; visibility: hidden !important; pointer-events: none !important; }');
    st.textContent = rules.join('\n');
  }

  function applyAdFilterCss(selectors) {
    let st = document.getElementById('__hud_adfilter_css');
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_adfilter_css';
      (document.head || document.documentElement).appendChild(st);
    }
    if (!Array.isArray(selectors) || selectors.length === 0) {
      st.textContent = '';
      return;
    }
    const chunks = [];
    const clean = selectors.filter(s => typeof s === 'string' && s.trim().length > 0 && s.indexOf(String.fromCharCode(123)) === -1);
    for (let i = 0; i < clean.length; i += 25) {
      chunks.push(clean.slice(i, i + 25).join(', ') + ' { display: none !important; }');
    }
    st.textContent = chunks.join('\n');
  }

  function buildCssForDarkRule(rule) {
    if (!rule || typeof rule !== 'object') return '';
    const sel = typeof rule.selector === 'string' ? rule.selector.trim() : '';
    const mode = typeof rule.mode === 'string' ? rule.mode.trim() : 'bg_text';
    if (!sel || sel.length > 220) return '';
    const isGray = hudDarkBgStyle === 'gray';
    const bgHex = isGray ? '#16181c' : '#000000';
    const cardHex = isGray ? '#1d2026' : '#0c0e11';
    if (mode === 'bg_only') {
      return sel + ' { color-scheme: dark !important; background-color: ' + cardHex + ' !important; background-image: none !important; }';
    }
    if (mode === 'bg_text') {
      return sel + ' { color-scheme: dark !important; background-color: ' + cardHex + ' !important; background-image: none !important; color: #e2e6ec !important; }\n' +
             sel + ' :is(p, span, div, h1, h2, h3, h4, h5, h6, li, td, th, label, strong, b, em, small, time) { color: #e2e6ec !important; }\n' +
             sel + ' a { color: #38bdf8 !important; }';
    }
    if (mode === 'text_only') {
      return sel + ', ' + sel + ' :is(p, span, div, h1, h2, h3, h4, h5, h6, li, td, th, label, a) { color: #e2e6ec !important; text-shadow: none !important; }';
    }
    if (mode === 'dim_media') {
      return sel + ' { color-scheme: dark !important; background-color: ' + bgHex + ' !important; filter: brightness(0.78) contrast(1.04) !important; }';
    }
    if (mode === 'strip_bg') {
      return sel + ' { color-scheme: dark !important; background-image: none !important; background-color: ' + cardHex + ' !important; color: #e2e6ec !important; }';
    }
    if (mode === 'invert_soft') {
      return sel + ' { filter: invert(0.86) hue-rotate(180deg) !important; will-change: filter; }';
    }
    return sel + ' { color-scheme: dark !important; background-color: ' + cardHex + ' !important; color: #e2e6ec !important; }';
  }

  let activeHudDarkRules = Array.isArray(cfg.darkRules) ? cfg.darkRules : [];

  function applyDarkRules(rules) {
    activeHudDarkRules = Array.isArray(rules) ? rules : [];
    let st = document.getElementById('__hud_custom_dark_rules');
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_custom_dark_rules';
      (document.head || document.documentElement).appendChild(st);
    }
    if (activeHudDarkRules.length === 0) {
      st.textContent = '';
      return;
    }
    const cssParts = [];
    for (let i = 0; i < activeHudDarkRules.length; i++) {
      const ruleCss = buildCssForDarkRule(activeHudDarkRules[i]);
      if (ruleCss) cssParts.push(ruleCss);
    }
    st.textContent = cssParts.join('\n');
  }

  window.__hudApplyDarkRules = applyDarkRules;

  if (!isInternal && !isSubFrame && cfg.blockedSelectors && cfg.blockedSelectors.length > 0) {
    applyBlockedSelectors(cfg.blockedSelectors);
  }
  if (!isInternal && !isSubFrame && activeHudDarkRules.length > 0) {
    applyDarkRules(activeHudDarkRules);
  }
  if (!isInternal && !isSubFrame && cfg.adFilterCss && cfg.adFilterCss.length > 0) {
    applyAdFilterCss(cfg.adFilterCss);
  }
  window.__hudSetFullArticleImages = function(enabled) {
    if (isInternal || isSubFrame) return;
    let artImgCss = document.getElementById('__hud_article_full_img_css');
    if (enabled === false) {
      if (artImgCss) artImgCss.remove();
      return;
    }
    if (!artImgCss) {
      artImgCss = document.createElement('style');
      artImgCss.id = '__hud_article_full_img_css';
      artImgCss.textContent =
        ':is(article.article-container, .article-content, .post-content, .entry-content, .article-body, .text-holder) :is(figure, picture, [class*="article-image" i], [class*="article-photo" i], [class*="img-holder" i], [class*="image-holder" i], [class*="photo-holder" i], [class*="featured-image" i]):not([class*="thumb" i]):not([class*="preview" i]):not([class*="latest" i]):not([class*="najnovije" i]):not([class*="list" i]):not([class*="feed" i]):not([class*="item" i]) {' +
        ' width: 100% !important; max-width: 100% !important; max-height: 45vh !important; overflow: hidden !important; margin-left: 0 !important; margin-right: 0 !important; padding-left: 0 !important; padding-right: 0 !important; box-sizing: border-box !important;' +
        '}\n' +
        ':is(article.article-container, .article-content, .post-content, .entry-content, .article-body, .text-holder) :is(figure, picture, [class*="article-image" i], [class*="article-photo" i], [class*="img-holder" i], [class*="image-holder" i], [class*="photo-holder" i], [class*="featured-image" i]):not([class*="thumb" i]):not([class*="preview" i]):not([class*="latest" i]):not([class*="najnovije" i]):not([class*="list" i]):not([class*="feed" i]):not([class*="item" i]) img:not([class*="avatar" i]):not([class*="author" i]):not([class*="icon" i]):not([class*="_small" i]):not([class*="small" i]):not([class*="logo" i]):not([class*="emoji" i]):not([class*="thumb" i]) {' +
        ' display: block !important; width: 100% !important; max-width: 100% !important; max-height: 45vh !important; height: auto !important; object-fit: contain !important; margin-left: 0 !important; margin-right: 0 !important;' +
        '}';
      (document.head || document.documentElement).appendChild(artImgCss);
    }
  };
  if (!isInternal && !isSubFrame && cfg.fullArticleImages === true) {
    window.__hudSetFullArticleImages(true);
  }
  if (!isInternal && !isSubFrame && __hudIsStrictAntiTaintHost) {
    try {
      if (location.search && location.search.indexOf('_as_bfa_retry') !== -1) {
        const cleanUrl = new URL(location.href);
        cleanUrl.searchParams.delete('_as_bfa_retry');
        history.replaceState(null, '', cleanUrl.pathname + cleanUrl.search + cleanUrl.hash);
      }
    } catch (e) {}
    function cleanAdShieldWall() {
      try {
        const bodyTxt = document.body ? (document.body.innerText || '') : '';
        if (bodyTxt.indexOf('Please allow ads on this site') === -1
            && bodyTxt.indexOf('html-load.com is tainted') === -1
            && bodyTxt.indexOf('First party stylesheet error') === -1
            && bodyTxt.indexOf('Allow first party stylesheet') === -1
            && bodyTxt.indexOf('Allow Ads to Continue') === -1) {
          return;
        }
        const candidates = document.querySelectorAll('div, section, aside, iframe');
        for (let i = 0; i < candidates.length; i++) {
          const el = candidates[i];
          if (!el || isHudOwnEl(el)) continue;
          const cs = getComputedStyle(el);
          if (cs.position !== 'fixed' && cs.position !== 'absolute') continue;
          const txt = el.innerText || '';
          if (txt.indexOf('Please allow ads on this site') !== -1
              || txt.indexOf('html-load.com is tainted') !== -1
              || txt.indexOf('First party stylesheet error') !== -1
              || txt.indexOf('Allow first party stylesheet') !== -1
              || txt.indexOf('error-report.com') !== -1) {
            el.style.setProperty('display', 'none', 'important');
            el.style.setProperty('visibility', 'hidden', 'important');
            el.style.setProperty('pointer-events', 'none', 'important');
          }
        }
        if (document.documentElement) document.documentElement.style.setProperty('overflow', 'auto', 'important');
        if (document.body) document.body.style.setProperty('overflow', 'auto', 'important');
      } catch (e) {}
    }
    document.addEventListener('DOMContentLoaded', cleanAdShieldWall, { once: true });
    window.addEventListener('load', function() {
      cleanAdShieldWall();
      setTimeout(cleanAdShieldWall, 800);
      setTimeout(cleanAdShieldWall, 2200);
    }, { once: true });
  }
  if (!isInternal && !isSubFrame && cfg.adblockEnabled && !__hudIsStrictAntiTaintHost) {
    const builtinAdCss = document.createElement('style');
    builtinAdCss.id = '__hud_builtin_ad_css';
    builtinAdCss.textContent = [
      'ins.adsbygoogle',
      '[id^="div-gpt-ad"]',
      '[data-google-query-id]',
      '[data-ad-slot]',
      '[data-ad-unit]',
      'iframe[src*="doubleclick.net"]',
      'iframe[src*="googlesyndication.com"]',
      'iframe[src*="safeframe"]',
      'iframe[id^="google_ads_iframe"]',
      '.adsbygoogle',
      '.ad-banner',
      '.banner-ad',
      '.adsbox',
      '.ad-container:not(:has(video))',
      '.ad-wrapper:not(:has(video))',
      'div[id^="ad-slot-"]',
      'div[id^="ad_slot_"]',
      'ins.adsbygoogle[data-vignette-loaded]',
      'ins.adsbygoogle[data-ad-status="filled"][style*="position: fixed"]',
      'div[id^="google_vignette"]',
      'iframe[id^="aswift_"][style*="position: fixed"]',
      'iframe[id^="google_esf"]',
      '[class*="sticky-ad" i]',
      '[id*="sticky-ad" i]',
      '[class*="bottom-banner" i]',
      '[class*="sticky-banner" i]'
    ].join(', ') + ' { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; max-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }';
    (document.head || document.documentElement).appendChild(builtinAdCss);

    function dismissGoogleVignetteAndStickyBars() {
      try {
        if (location.hash && location.hash.indexOf('google_vignette') !== -1) {
          history.replaceState(null, '', location.pathname + location.search);
        }
        const fixedEls = document.querySelectorAll('ins.adsbygoogle, div, aside, section, iframe');
        const vw = window.innerWidth || 360;
        const vh = window.innerHeight || 780;
        for (let i = 0; i < fixedEls.length; i++) {
          const el = fixedEls[i];
          if (!el || isHudOwnEl(el)) continue;
          const cs = getComputedStyle(el);
          if (cs.position !== 'fixed' && cs.position !== 'sticky') continue;
          const r = el.getBoundingClientRect();
          const clsId = ((typeof el.className === 'string' ? el.className : '') + ' ' + (el.id || '')).toLowerCase();
          // Fullscreen Google Vignette / Interstitial overlay
          if (r.width >= vw * 0.85 && r.height >= vh * 0.75 && Number(cs.zIndex) >= 100) {
            if (el.tagName === 'INS' || el.tagName === 'IFRAME' || /(vignette|adsbygoogle|google|interstitial|modal|popup|overlay|ad)/.test(clsId) || el.querySelector('ins.adsbygoogle, iframe[id^="aswift_"], iframe[src*="doubleclick"], iframe[src*="googlesyndication"]')) {
              el.style.setProperty('display', 'none', 'important');
              el.style.setProperty('visibility', 'hidden', 'important');
              el.style.setProperty('pointer-events', 'none', 'important');
              if (document.documentElement) document.documentElement.style.setProperty('overflow', 'auto', 'important');
              if (document.body) document.body.style.setProperty('overflow', 'auto', 'important');
              continue;
            }
          }
          // Bottom floating promo/ad pill bar (e.g. plavakamenica.hr "Gastronomska iskustva" with ×)
          const isBottomBar = r.width >= vw * 0.65 && r.height >= 34 && r.height <= 220 && (vh - r.bottom) <= 28 && r.top > vh * 0.5;
          if (isBottomBar && !el.querySelector('nav, input, form, video, audio')) {
            const hasClose = Boolean(el.querySelector('button, [role="button"], [class*="close" i], [aria-label*="close" i], [aria-label*="zatvori" i]'));
            if (hasClose || /(ad|banner|promo|sponsor|sticky|float|widget|notice|toast|gastro|tag)/.test(clsId)) {
              el.style.setProperty('display', 'none', 'important');
              el.style.setProperty('visibility', 'hidden', 'important');
              el.style.setProperty('pointer-events', 'none', 'important');
            }
          }
        }
      } catch (e) {}
    }

    window.addEventListener('hashchange', dismissGoogleVignetteAndStickyBars, true);

    function collapseLateAdSlots(root) {
      const scope = root && root.querySelectorAll ? root : document;
      try {
        dismissGoogleVignetteAndStickyBars();
        const adNodes = scope.querySelectorAll(
          'ins.adsbygoogle, [id^="div-gpt-ad"], [data-google-query-id], [data-ad-slot], iframe[src*="doubleclick.net"], iframe[src*="googlesyndication.com"], iframe[src*="safeframe"], iframe[id^="google_ads_iframe"]'
        );
        for (let i = 0; i < adNodes.length; i++) {
          const n = adNodes[i];
          if (!n || n.getAttribute('data-hud-ad-collapsed') === '1') continue;
          n.setAttribute('data-hud-ad-collapsed', '1');
          n.style.setProperty('display', 'none', 'important');
          const p = n.parentElement;
          if (p && p !== document.body && p !== document.documentElement) {
            const pCls = ((typeof p.className === 'string' ? p.className : '') + ' ' + (p.id || '')).toLowerCase();
            if (/(^|[-_\s])(ad|ads|advert|banner|promo|sponsor|gpt|dfp)([-_\s]|$)/.test(pCls) && !p.querySelector('article, p, video, h1, h2, h3')) {
              p.style.setProperty('display', 'none', 'important');
            }
          }
        }
      } catch (e) {}
    }

    let adSweepQueued = false;
    const adDomObserver = new MutationObserver(function() {
      if (adSweepQueued) return;
      adSweepQueued = true;
      requestAnimationFrame(function() {
        adSweepQueued = false;
        collapseLateAdSlots(document.body || document.documentElement);
      });
    });

    document.addEventListener('DOMContentLoaded', function() {
      collapseLateAdSlots(document.body);
      if (document.body) {
        adDomObserver.observe(document.body, { childList: true, subtree: true });
      }
    }, { once: true });
    window.addEventListener('load', function() {
      collapseLateAdSlots(document.body);
      setTimeout(function() { collapseLateAdSlots(document.body); }, 900);
      setTimeout(function() { collapseLateAdSlots(document.body); }, 2400);
    }, { once: true });
  }
  let hudHasActiveStylus = false;
  function ensureStylusAtEndOfDom() {
    const st = document.getElementById('__hud_stylus_css');
    const root = document.documentElement || document.head;
    if (st && root && st.parentNode !== root) {
      root.appendChild(st);
    } else if (st && root && root.lastElementChild !== st) {
      root.appendChild(st);
    }
  }
  function applyStylusCss(cssText, allowRevealNow) {
    let st = document.getElementById('__hud_stylus_css');
    if (!cssText || typeof cssText !== 'string' || !cssText.trim()) {
      hudHasActiveStylus = false;
      if (st) st.remove();
      return;
    }
    hudHasActiveStylus = true;
    const root = document.documentElement || document.head;
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_stylus_css';
    }
    st.textContent = cssText;
    if (root) root.appendChild(st);
    // Only reveal when DOM is ready (or explicitly forced from Styler UI / onPageFinished),
    // NEVER prematurely at document_start before page stylesheets finish parsing!
    if (allowRevealNow || (document.readyState !== 'loading' && document.body)) {
      const pre = document.getElementById('__hud_pre_dark');
      if (pre) pre.remove();
      requestAnimationFrame(function() {
        ensureStylusAtEndOfDom();
        requestAnimationFrame(function() {
          try {
            if (window.HudBridge && typeof window.HudBridge.onDarkReady === 'function') {
              window.HudBridge.onDarkReady();
            }
          } catch (e) {}
        });
      });
    }
  }
  if (!isInternal && !isSubFrame && cfg.stylusCss) {
    applyStylusCss(cfg.stylusCss, false);
    document.addEventListener('DOMContentLoaded', function() {
      if (!hudHasActiveStylus) return;
      ensureStylusAtEndOfDom();
      const pre = document.getElementById('__hud_pre_dark');
      if (pre) pre.remove();
      requestAnimationFrame(function() {
        ensureStylusAtEndOfDom();
        requestAnimationFrame(function() {
          try {
            if (window.HudBridge && typeof window.HudBridge.onDarkReady === 'function') {
              window.HudBridge.onDarkReady();
            }
          } catch (e) {}
        });
      });
    }, { once: true });
    window.addEventListener('load', function() {
      if (hudHasActiveStylus) {
        ensureStylusAtEndOfDom();
      }
    }, { once: true });
  }
  function rgbStringToHex(str, fallback) {
    if (!str || str === 'transparent') return fallback;
    const m = str.match(/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)/i);
    if (!m) return fallback;
    const a = m[4] !== undefined ? parseFloat(m[4]) : 1;
    if (!isNaN(a) && a < 0.12) return fallback;
    const toHex = function(v) {
      const n = Math.max(0, Math.min(255, Math.round(parseFloat(v) || 0)));
      return n.toString(16).padStart(2, '0');
    };
    return '#' + toHex(m[1]) + toHex(m[2]) + toHex(m[3]);
  }

  window.__hudExtractPageCss = function() {
    const pre = document.getElementById('__hud_pre_dark');
    const fd = document.getElementById('__hud_force_dark');
    const et = document.getElementById('__hud_early_text');
    const st = document.getElementById('__hud_stylus_css');
    const soc = document.getElementById('__hud_social_embed_dark');
    const disabledList = [];
    [pre, fd, et, st, soc].forEach(function(el) {
      if (el && !el.disabled) {
        el.disabled = true;
        disabledList.push(el);
      }
    });

    const tempHidden = [];
    document.querySelectorAll('[data-hud-obg], [data-hud-ofg], [data-hud-obd]').forEach(function(el) {
      tempHidden.push({
        el: el,
        bg: el.style.getPropertyValue('background-color'),
        bgPrio: el.style.getPropertyPriority('background-color'),
        fg: el.style.getPropertyValue('color'),
        fgPrio: el.style.getPropertyPriority('color'),
        bd: el.style.getPropertyValue('border-color'),
        bdPrio: el.style.getPropertyPriority('border-color')
      });
      if (el.hasAttribute('data-hud-obg')) {
        const obg = el.getAttribute('data-hud-obg');
        if (obg) el.style.setProperty('background-color', obg);
        else el.style.removeProperty('background-color');
      }
      if (el.hasAttribute('data-hud-ofg')) {
        const ofg = el.getAttribute('data-hud-ofg');
        if (ofg) el.style.setProperty('color', ofg);
        else el.style.removeProperty('color');
      }
      if (el.hasAttribute('data-hud-obd')) {
        const obd = el.getAttribute('data-hud-obd');
        if (obd) el.style.setProperty('border-color', obd);
        else el.style.removeProperty('border-color');
      }
    });

    let bg = '#ffffff', card = '#f4f5f7', text = '#111827', accent = '#2563eb', btn = '#e5e7eb';
    try {
      const bodyCs = document.body ? getComputedStyle(document.body) : null;
      const htmlCs = document.documentElement ? getComputedStyle(document.documentElement) : null;
      bg = rgbStringToHex(bodyCs && bodyCs.backgroundColor, rgbStringToHex(htmlCs && htmlCs.backgroundColor, '#ffffff'));
      text = rgbStringToHex(bodyCs && bodyCs.color, '#111827');

      const cardEl = document.querySelector('article, main, section, header, [class*="card"], [class*="box"], [class*="container"]');
      if (cardEl) {
        card = rgbStringToHex(getComputedStyle(cardEl).backgroundColor, bg);
      } else {
        card = bg;
      }

      const linkEl = document.querySelector('a[href]');
      if (linkEl) {
        accent = rgbStringToHex(getComputedStyle(linkEl).color, '#2563eb');
      }

      const btnEl = document.querySelector('button, [role="button"], input[type="submit"], nav');
      if (btnEl) {
        btn = rgbStringToHex(getComputedStyle(btnEl).backgroundColor, card);
      } else {
        btn = card;
      }
    } catch (e) {}

    const cssChunks = [];
    let totalLen = 0;
    try {
      const sheets = document.styleSheets || [];
      for (let i = 0; i < sheets.length && totalLen < 5500; i++) {
        const sheet = sheets[i];
        const owner = sheet.ownerNode;
        if (owner && owner.id && owner.id.startsWith('__hud_')) continue;
        try {
          const rules = sheet.cssRules || sheet.rules;
          if (!rules) continue;
          for (let r = 0; r < rules.length && totalLen < 5500; r++) {
            const ruleTxt = rules[r].cssText;
            if (ruleTxt && ruleTxt.length < 600) {
              cssChunks.push(ruleTxt);
              totalLen += ruleTxt.length + 1;
            }
          }
        } catch (secErr) {
          if (sheet.href) {
            const imp = '@import url("' + sheet.href + '");';
            cssChunks.push(imp);
            totalLen += imp.length + 1;
          }
        }
      }
    } catch (e) {}

    tempHidden.forEach(function(item) {
      if (item.bg) item.el.style.setProperty('background-color', item.bg, item.bgPrio);
      else item.el.style.removeProperty('background-color');
      if (item.fg) item.el.style.setProperty('color', item.fg, item.fgPrio);
      else item.el.style.removeProperty('color');
      if (item.bd) item.el.style.setProperty('border-color', item.bd, item.bdPrio);
      else item.el.style.removeProperty('border-color');
    });
    disabledList.forEach(function(el) { el.disabled = false; });

    const headerComment = '/* Original site palette: bg=' + bg + ', card=' + card + ', text=' + text + ', accent=' + accent + ', btn=' + btn + ' */\n';
    const rawCss = headerComment + (cssChunks.length > 0
      ? cssChunks.join('\n')
      : ('html, body { background-color: ' + bg + ' !important; color: ' + text + ' !important; }\na { color: ' + accent + ' !important; }'));

    return JSON.stringify({
      bg: bg,
      card: card,
      text: text,
      accent: accent,
      btn: btn,
      rawCss: rawCss
    });
  };

  window.__hudApplySelectors = applyBlockedSelectors;
  window.__hudApplyAdFilterCss = applyAdFilterCss;
  window.__hudApplyStylusCss = applyStylusCss;

  // ---------------------------------------------------------------------------
  // 2b. EMBEDDED APPLETS / WIDGETS BLOCKER (PRESERVES VIDEO PLAYERS)
  // ---------------------------------------------------------------------------
  let hudBlockEmbeds = Boolean(cfg.blockEmbeds) && !isInternal && !isSubFrame;
  const VIDEO_EMBED_ALLOW_RE = /(youtube\.com|youtube-nocookie\.com|youtu\.be|vimeo\.com|player\.vimeo\.com|dailymotion\.com|twitch\.tv|player\.twitch\.tv|streamable\.com|rumble\.com|vidyard\.com|jwplatform\.com|jwplayer\.com|jwpcdn\.com|brid\.tv|index\.hr|cloudflarestream\.com|videodelivery\.net|vjs\.zencdn\.net|b-cdn\.net|brightcove|spotify\.com|soundcloud\.com|facebook\.com\/plugins\/video)/i;
  let embedObserver = null;

  function ensureEmbedBlockerStyle(enabled) {
    let st = document.getElementById('__hud_block_embeds_css');
    if (!enabled) {
      if (st) st.remove();
      return;
    }
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_block_embeds_css';
      st.textContent =
        'embed, object, applet, iframe[data-hud-blocked-embed="1"], [data-hud-blocked-embed="1"] {' +
        ' display: none !important; visibility: hidden !important; width: 0 !important; height: 0 !important;' +
        ' min-height: 0 !important; margin: 0 !important; padding: 0 !important; border: 0 !important; pointer-events: none !important;' +
        '}';
      (document.head || document.documentElement).appendChild(st);
    }
  }

  function isAllowedVideoFrame(el) {
    try {
      const src = (el.getAttribute('src') || el.getAttribute('data-src') || el.getAttribute('data-lazy-src') || '').trim();
      if (!src) return false;
      return VIDEO_EMBED_ALLOW_RE.test(src);
    } catch (e) {
      return false;
    }
  }

  function blockSingleEmbedNode(el) {
    if (!el || el.nodeType !== 1 || !hudBlockEmbeds) return;
    const tag = el.tagName;
    if (tag === 'IFRAME') {
      if (isAllowedVideoFrame(el)) return;
      if (el.getAttribute('data-hud-blocked-embed') !== '1') {
        el.setAttribute('data-hud-blocked-embed', '1');
        try {
          if (el.getAttribute('src') && el.getAttribute('src') !== 'about:blank') {
            el.setAttribute('src', 'about:blank');
          }
          if (el.hasAttribute('srcdoc')) el.removeAttribute('srcdoc');
        } catch (e) {}
      }
    } else if (tag === 'EMBED' || tag === 'OBJECT' || tag === 'APPLET') {
      el.setAttribute('data-hud-blocked-embed', '1');
    } else if (tag === 'DIV' || tag === 'SECTION' || tag === 'ASIDE') {
      // Also catch inline interactive calculator/poll widget containers when marked by common widget attributes
      try {
        const cls = (typeof el.className === 'string' ? el.className : '') + ' ' + (el.id || '');
        if (/\b(datawrapper|infogram|flourish|apester|playbuzz|riddle|quiz-widget|poll-widget|kalkulator|calculator-widget)\b/i.test(cls)) {
          el.setAttribute('data-hud-blocked-embed', '1');
        }
      } catch (e) {}
    }
  }

  function sweepBlockedEmbeds(root) {
    if (!hudBlockEmbeds || !root || !root.querySelectorAll) return;
    try {
      if (root.nodeType === 1) blockSingleEmbedNode(root);
      const nodes = root.querySelectorAll('iframe, embed, object, applet, [class*="datawrapper"], [class*="infogram"], [class*="flourish"], [id*="kalkulator"], [class*="kalkulator"]');
      for (let i = 0; i < nodes.length; i++) {
        blockSingleEmbedNode(nodes[i]);
      }
    } catch (e) {}
  }

  function startEmbedObserver() {
    if (embedObserver || !hudBlockEmbeds) return;
    const target = document.body || document.documentElement;
    if (!target) return;
    let embedPending = [];
    let embedScheduled = false;
    embedObserver = new MutationObserver(function(mutations) {
      if (!hudBlockEmbeds) return;
      for (let i = 0; i < mutations.length; i++) {
        const added = mutations[i].addedNodes;
        for (let j = 0; j < added.length; j++) {
          if (added[j].nodeType === 1) embedPending.push(added[j]);
        }
      }
      if (!embedScheduled && embedPending.length > 0) {
        embedScheduled = true;
        requestAnimationFrame(function() {
          embedScheduled = false;
          if (!hudBlockEmbeds) { embedPending = []; return; }
          const batch = embedPending;
          embedPending = [];
          for (let k = 0; k < batch.length; k++) {
            sweepBlockedEmbeds(batch[k]);
          }
        });
      }
    });
    embedObserver.observe(target, { childList: true, subtree: true });
  }

  function stopEmbedObserver() {
    if (embedObserver) {
      embedObserver.disconnect();
      embedObserver = null;
    }
  }

  window.__hudSetBlockEmbeds = function(enabled) {
    hudBlockEmbeds = Boolean(enabled) && !isInternal && !isSubFrame;
    ensureEmbedBlockerStyle(hudBlockEmbeds);
    if (hudBlockEmbeds) {
      sweepBlockedEmbeds(document.body || document.documentElement);
      startEmbedObserver();
    } else {
      stopEmbedObserver();
    }
  };

  if (hudBlockEmbeds) {
    ensureEmbedBlockerStyle(true);
    sweepBlockedEmbeds(document.documentElement);
    document.addEventListener('DOMContentLoaded', function() {
      sweepBlockedEmbeds(document.body);
      startEmbedObserver();
    }, { once: true });
  }

  // ---------------------------------------------------------------------------
  // 3. AUTO COOKIE-BANNER KILLER
  // ---------------------------------------------------------------------------
  if (cfg.cookieKiller && !isInternal && !isSubFrame) {
    const cookieStyle = document.createElement('style');
    cookieStyle.id = '__hud_cookie_killer';
    cookieStyle.textContent = [
      '#onetrust-consent-sdk', '#onetrust-banner-sdk', '.onetrust-pc-dark-filter',
      '#CybotCookiebotDialog', '#CybotCookiebotDialogBodyUnderlay',
      '#didomi-host', '.didomi-popup-backdrop',
      '.qc-cmp2-container', '#qc-cmp2-main', '#usercentrics-root',
      '.fc-consent-root', '.fc-dialog-overlay',
      '#cookie-law-info-bar', '.cky-consent-container',
      '.cc-window', '.cc-banner', '#cookie-notice', '#cookieNotice', '#cookieBanner',
      '.cookie-banner', '.cookie-consent', '.cookie-popup', '.cookie-modal',
      '.gdpr-banner', '#gdpr-cookie-message',
      '#truste-consent-track', '.truste_overlay', '.truste_box_overlay',
      '#sp_message_container_0', 'div[id^="sp_message_container_"]',
      '.cmp-root', '#cmpbox', '#cmpbox2'
    ].join(',\n') + ' { display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }';
    (document.head || document.documentElement).appendChild(cookieStyle);

    function unlockPageScrollOnce() {
      try {
        const htmlSt = getComputedStyle(document.documentElement);
        if (htmlSt.overflow === 'hidden' || htmlSt.overflowY === 'hidden') {
          document.documentElement.style.setProperty('overflow', 'auto', 'important');
        }
        if (document.body) {
          const bodySt = getComputedStyle(document.body);
          if (bodySt.overflow === 'hidden' || bodySt.overflowY === 'hidden') {
            document.body.style.setProperty('overflow', 'auto', 'important');
            document.body.style.setProperty('position', 'static', 'important');
          }
        }
      } catch (e) {}
    }
    document.addEventListener('DOMContentLoaded', unlockPageScrollOnce, { once: true });
    window.addEventListener('load', function() {
      unlockPageScrollOnce();
      setTimeout(unlockPageScrollOnce, 1200);
    }, { once: true });
  }

  // ---------------------------------------------------------------------------
  // 3b. CONSENT-O-MATIC AUTO-CONSENT HANDLER (LOW-OVERHEAD, ZERO REFLOW SPAM)
  // ---------------------------------------------------------------------------
  if (cfg.consentMaticEnabled && !isInternal && !isSubFrame) {
    const wantAccept = cfg.consentMaticMode === 'accept';
    const combinedSelector = (wantAccept ? [
      '#didomi-notice-agree-button', '.didomi-button-accept',
      '#onetrust-accept-btn-handler',
      '#CybotCookiebotDialogBodyLevelButtonAccept', '#CybotCookiebotDialogBodyButtonAcceptAll',
      '[data-testid="uc-accept-all-button"]',
      '.fc-cta-consent', '.sp_choice_type_ACCEPT_ALL',
      '#cmpwelcomebtyes', 'button[aria-label*="Accept" i]', 'button[aria-label*="Prihvati" i]'
    ] : [
      '#didomi-notice-disagree-button', '.didomi-continue-without-agreeing', '.didomi-button-reject',
      '#onetrust-reject-all-handler', '.ot-pc-refuse-all-handler',
      '#CybotCookiebotDialogBodyLevelButtonDecline', '#CybotCookiebotDialogBodyButtonDecline',
      '[data-testid="uc-deny-all-button"]',
      '.fc-cta-do-not-consent', '.sp_choice_type_REJECT_ALL',
      '#cmpwelcomebtno', '.qc-cmp2-summary-buttons button:first-child',
      'button[aria-label*="Reject" i]', 'button[aria-label*="Decline" i]',
      'button[aria-label*="Odbij" i]', 'button[aria-label*="Samo nuž" i]'
    ]).join(',');
    const consentTextRe = wantAccept
      ? /^(accept all|allow all|agree|prihvati sve|prihvati i zatvori|dopusti sve|slažem se|razumijem)$/i
      : /^(reject all|decline all|deny all|only necessary|necessary only|odbij sve|samo nužni|samo nužni kolačići|ne prihvaćam|nastavi bez pristanka)$/i;
    const consentContainerSel = '#didomi-host, #didomi-popup, [id*="cookie" i], [class*="cookie" i], [id*="consent" i], [class*="consent" i], [id*="gdpr" i], [class*="gdpr" i], [role="dialog"]';

    function unlockScrollAfterConsent() {
      try {
        if (document.documentElement) document.documentElement.style.setProperty('overflow', 'auto', 'important');
        if (document.body) {
          document.body.style.setProperty('overflow', 'auto', 'important');
          document.body.style.setProperty('position', 'static', 'important');
        }
      } catch (e) {}
    }

    function runConsentPass(scanContainers, rootNode) {
      const scope = rootNode || document.body;
      if (!scope) return;
      try {
        const direct = scope.querySelector ? scope.querySelector(combinedSelector) : null;
        if (direct && typeof direct.click === 'function') {
          direct.click();
          unlockScrollAfterConsent();
          return;
        }
        if (scanContainers && scope.querySelectorAll) {
          const modals = scope.querySelectorAll(consentContainerSel);
          for (let m = 0; m < modals.length && m < 8; m++) {
            const btns = modals[m].querySelectorAll('button, a[role="button"], [role="button"]');
            for (let j = 0; j < btns.length && j < 24; j++) {
              const b = btns[j];
              const txt = (b.innerText || b.textContent || '').trim();
              if (txt && txt.length <= 42 && consentTextRe.test(txt)) {
                b.click();
                unlockScrollAfterConsent();
                return;
              }
            }
          }
          const allNodes = scope.querySelectorAll('*');
          for (let k = 0; k < allNodes.length; k++) {
            const sr = allNodes[k].shadowRoot || __hudShadowRoots.get(allNodes[k]);
            if (sr) runConsentPass(true, sr);
          }
        }
      } catch (e) {}
    }

    document.addEventListener('DOMContentLoaded', function() {
      runConsentPass(true, document.body);
      setTimeout(function() { runConsentPass(true, document.body); }, 600);
      setTimeout(function() { runConsentPass(true, document.body); }, 1600);
      setTimeout(function() { runConsentPass(true, document.body); }, 3200);
      if (document.body) {
        let cTimer = null;
        const cObs = new MutationObserver(function() {
          if (cTimer) return;
          cTimer = setTimeout(function() {
            cTimer = null;
            runConsentPass(true, document.body);
          }, 250);
        });
        cObs.observe(document.body, { childList: true, subtree: true });
        setTimeout(function() { cObs.disconnect(); }, 12000);
      }
    }, { once: true });
    window.addEventListener('load', function() {
      runConsentPass(true, document.body);
      setTimeout(function() { runConsentPass(true, document.body); }, 1200);
    }, { once: true });
  }

  // ---------------------------------------------------------------------------
  // 3c. YOUTUBE AD-SKIPPER & STREAM PRESERVATION (SAFE AGAINST 60s MID-ROLL STALLS)
  // ---------------------------------------------------------------------------
  function isYouTubeDomainNow() {
    const h = (location.hostname || '').replace(/^www\./, '').toLowerCase();
    return h === 'youtube.com' || h.endsWith('.youtube.com') || h === 'youtu.be';
  }

  if (cfg.youtubeAdSkipEnabled && !isInternal && !isSubFrame && isYouTubeDomainNow()) {
    const ytHideCss = document.createElement('style');
    ytHideCss.id = '__hud_yt_ad_css';
    ytHideCss.textContent =
      'ytd-ad-slot-renderer, ytm-promoted-sparkles-web-renderer, ' +
      'ytm-companion-slot, ytd-banner-promo-renderer, .ytp-ad-overlay-container, ' +
      'ytm-ad-slot-renderer { display: none !important; }';
    (document.head || document.documentElement).appendChild(ytHideCss);

    let ytAdMutedByUs = false;
    setInterval(function() {
      if (!isYouTubeDomainNow()) return;
      try {
        const skipBtns = document.querySelectorAll(
          '.ytp-skip-ad-button, .ytp-ad-skip-button, .ytp-ad-skip-button-modern, button[class*="skip-button"]'
        );
        skipBtns.forEach(btn => {
          if (btn && btn.offsetParent !== null && typeof btn.click === 'function') {
            try { btn.click(); } catch (e) {}
          }
        });

        // Auto-dismiss YouTube "Video paused. Continue watching?" idle popup
        const confirmBtn = document.querySelector('yt-confirm-dialog-renderer #confirm-button button, ytm-confirm-dialog-renderer button');
        if (confirmBtn && confirmBtn.offsetParent !== null) {
          try { confirmBtn.click(); } catch (e) {}
        }

        const video = document.querySelector('video.html5-main-video, #movie_player video, video');
        const activeAdPlayer = document.querySelector(
          '.html5-video-player.ad-showing, .html5-video-player.ad-interrupting, #movie_player.ad-showing, #movie_player.ad-interrupting'
        );
        const isRealAdPlaying = Boolean(
          activeAdPlayer &&
          activeAdPlayer.offsetParent !== null &&
          video &&
          isFinite(video.duration) &&
          video.duration > 0 &&
          video.duration <= 180
        );

        if (video) {
          if (isRealAdPlaying) {
            if (!video.muted) {
              video.muted = true;
              ytAdMutedByUs = true;
            }
            if (video.duration > video.currentTime + 0.5) {
              try { video.currentTime = Math.max(video.currentTime, video.duration - 0.15); } catch (e) {}
            }
            try { video.playbackRate = 16.0; } catch (e) {}
          } else {
            if (ytAdMutedByUs) {
              video.muted = false;
              video.removeAttribute('muted');
              if (video.volume < 0.25) video.volume = 1.0;
              ytAdMutedByUs = false;
            }
            if (video.playbackRate > 2.0) {
              try { video.playbackRate = 1.0; } catch (e) {}
            }
          }
        }
      } catch (e) {}
    }, 650);
  }

  // ---------------------------------------------------------------------------
  // 3c2. BLOCK VIDEO AUTOPLAY UNTIL USER CLICKS PLAY (WHEN cfg.videoAutoplay === false)
  // ---------------------------------------------------------------------------
  let hudVideoAutoplayAllowed = Boolean(cfg.videoAutoplay);
  let hudLastUserMediaTapTs = 0;

  let hudUserRequestedPlayAny = false;

  function markPlayerContainerUserStarted(targetEl) {
    hudLastUserMediaTapTs = Date.now();
    hudUserRequestedPlayAny = true;
    try {
      if (targetEl && targetEl.tagName === 'VIDEO' && targetEl.dataset) {
        targetEl.dataset.hudUserStarted = '1';
      }
      const wrap = targetEl && targetEl.closest
        ? targetEl.closest('video, .video-js, .jwplayer, .plyr, .brid, [class*="brid"], [class*="player"], [id*="brid"], [id*="player"], article, [class*="video"]')
        : null;
      if (wrap && wrap.querySelectorAll) {
        wrap.querySelectorAll('video').forEach(function(v) {
          if (v && v.dataset) v.dataset.hudUserStarted = '1';
        });
      }
    } catch (e) {}
  }

  if (!isInternal) {
    document.addEventListener('pointerdown', function(e) { markPlayerContainerUserStarted(e.target); }, true);
    document.addEventListener('touchend', function(e) { markPlayerContainerUserStarted(e.target); }, { capture: true, passive: true });
    document.addEventListener('click', function(e) { markPlayerContainerUserStarted(e.target); }, true);

    try {
      if (!__hudIsStrictAntiTaintHost && window.HTMLMediaElement && typeof window.HTMLMediaElement.prototype.play === 'function' && !window.HTMLMediaElement.prototype.play.__hudAutoplayWrapped) {
        const origMediaPlay = window.HTMLMediaElement.prototype.play;
        window.HTMLMediaElement.prototype.play = function() {
          if (!hudVideoAutoplayAllowed && this && this.tagName === 'VIDEO') {
            const recentlyTapped = (Date.now() - hudLastUserMediaTapTs) < 12000;
            const userInitiated = (this.dataset && this.dataset.hudUserStarted === '1') || hudUserRequestedPlayAny || recentlyTapped;
            if (!userInitiated) {
              try {
                this.removeAttribute('autoplay');
                this.autoplay = false;
                this.pause();
              } catch (e) {}
              return Promise.resolve();
            }
            if (this.dataset) this.dataset.hudUserStarted = '1';
          }
          return origMediaPlay.apply(this, arguments);
        };
        window.HTMLMediaElement.prototype.play.__hudAutoplayWrapped = true;
      }
    } catch (e) {}
  }

  window.__hudSetVideoAutoplay = function(allowed) {
    hudVideoAutoplayAllowed = Boolean(allowed);
    if (!hudVideoAutoplayAllowed) {
      try {
        document.querySelectorAll('video').forEach(function(v) {
          v.removeAttribute('autoplay');
          v.autoplay = false;
          if (!v.paused && (!v.dataset || v.dataset.hudUserStarted !== '1')) {
            v.pause();
          }
        });
      } catch (e) {}
    }
  };

  // ---------------------------------------------------------------------------
  // 3d. HTML5 VIDEO PLAYER, PERSISTENT AUDIO UNMUTE & STREAM DETECTOR
  // ---------------------------------------------------------------------------
  if (!isInternal) {
    function notifyNativeVideoPlaying() {
      __hudResumeAudioContexts();
      try {
        if (window.HudBridge && typeof window.HudBridge.onVideoPlaying === 'function') {
          window.HudBridge.onVideoPlaying();
        }
      } catch (e) {}
    }

    function notifyNativeVideoStopped() {
      try {
        const vids = document.querySelectorAll('video');
        for (let i = 0; i < vids.length; i++) {
          if (!vids[i].paused && !vids[i].ended) return;
        }
        if (window.HudBridge && typeof window.HudBridge.onVideoStopped === 'function') {
          window.HudBridge.onVideoStopped();
        }
      } catch (e) {}
    }

    function clickPlayerUnmuteButtonIfNeeded(video) {
      try {
        const wrap = video.closest('.video-js, .jwplayer, .plyr, .brid, [class*="brid"], [class*="player"], [id*="brid"], [id*="player"]') || video.parentElement;
        if (!wrap) return;
        const unmuteBtn = wrap.querySelector(
          '.vjs-mute-control.vjs-vol-0, .ytp-unmute, [aria-label*="Unmute" i], [aria-label*="Uključi zvuk" i], [class*="unmute" i], .brid-unmute-button'
        );
        if (unmuteBtn && unmuteBtn.offsetParent !== null && !unmuteBtn.dataset.hudAutoClicked) {
          unmuteBtn.dataset.hudAutoClicked = '1';
          unmuteBtn.click();
        }
      } catch (e) {}
    }

    function unmuteVideoIfNotUserMuted(video) {
      if (!video || video.tagName !== 'VIDEO') return;
      if (video.dataset && video.dataset.hudUserMuted === '1') return;
      if (video.dataset && video.dataset.hudSettingAudio === '1') return;
      try {
        const isAd = Boolean(document.querySelector('.html5-video-player.ad-showing, .html5-video-player.ad-interrupting, #movie_player.ad-showing'));
        if (isAd) return;
        if (video.muted || video.hasAttribute('muted') || video.volume < 0.25) {
          video.dataset.hudSettingAudio = '1';
          video.muted = false;
          video.removeAttribute('muted');
          if (video.volume < 0.25) video.volume = 1.0;
          setTimeout(function() {
            if (video.dataset) video.dataset.hudSettingAudio = '0';
          }, 30);
          clickPlayerUnmuteButtonIfNeeded(video);
        }
      } catch (e) {}
    }

    function hasVisibleCustomControls(video) {
      try {
        const wrap = video.closest('.video-js, .jwplayer, .plyr, .brid, [class*="brid"], [class*="player"], [id*="brid"], [id*="player"]') || video.parentElement;
        if (!wrap) return false;
        const ctrl = wrap.querySelector('.vjs-control-bar, .jw-controls, .plyr__controls, .brid-controls, [class*="control-bar"], [class*="controls"]');
        if (ctrl) {
          const st = getComputedStyle(ctrl);
          const r = ctrl.getBoundingClientRect();
          if (st.display !== 'none' && st.visibility !== 'hidden' && r.height >= 18 && r.width >= 80) {
            return true;
          }
        }
      } catch (e) {}
      return false;
    }

    function harvestVideoElementSources(video) {
      if (!video) return;
      try {
        if (video.currentSrc) __hudReportVideoUrl(video.currentSrc);
        if (video.src) __hudReportVideoUrl(video.src);
        const sources = video.querySelectorAll('source[src]');
        for (let i = 0; i < sources.length; i++) {
          __hudReportVideoUrl(sources[i].src || sources[i].getAttribute('src'));
        }
      } catch (e) {}
    }

    function ensureVideoUsable(video) {
      if (!video || video.tagName !== 'VIDEO') return;
      try {
        if (!hudVideoAutoplayAllowed) {
          video.removeAttribute('autoplay');
          video.autoplay = false;
          const recentlyTapped = (Date.now() - hudLastUserMediaTapTs) < 12000;
          const userOk = (video.dataset && video.dataset.hudUserStarted === '1') || hudUserRequestedPlayAny || recentlyTapped;
          if (!video.paused && !userOk) {
            try { video.pause(); } catch (e) {}
          }
        }
        harvestVideoElementSources(video);
        video.setAttribute('playsinline', '');
        video.setAttribute('webkit-playsinline', '');
        video.style.setProperty('pointer-events', 'auto', 'important');
        video.style.setProperty('visibility', 'visible', 'important');
        video.style.setProperty('opacity', '1', 'important');
        if (!video.controls && !hasVisibleCustomControls(video)) {
          video.controls = true;
          video.setAttribute('controls', 'controls');
        }
        if (!video.dataset.hudAudioHooked) {
          video.dataset.hudAudioHooked = '1';
          video.addEventListener('play', function() {
            harvestVideoElementSources(video);
            unmuteVideoIfNotUserMuted(video);
            notifyNativeVideoPlaying();
            setTimeout(function() { ensureVideoUsable(video); }, 120);
            setTimeout(function() { ensureVideoUsable(video); }, 450);
          }, true);
          video.addEventListener('playing', function() {
            harvestVideoElementSources(video);
            unmuteVideoIfNotUserMuted(video);
            notifyNativeVideoPlaying();
          }, true);
          video.addEventListener('loadedmetadata', function() {
            harvestVideoElementSources(video);
            unmuteVideoIfNotUserMuted(video);
          }, true);
          video.addEventListener('canplay', function() {
            unmuteVideoIfNotUserMuted(video);
          }, true);
          video.addEventListener('volumechange', function() {
            if (video.dataset && video.dataset.hudSettingAudio === '1') return;
            if (video.dataset && video.dataset.hudUserMuted === '1') return;
            if (!video.paused && (video.muted || video.volume === 0)) {
              unmuteVideoIfNotUserMuted(video);
            }
          }, true);
          video.addEventListener('pause', notifyNativeVideoStopped, true);
          video.addEventListener('ended', notifyNativeVideoStopped, true);
          video.addEventListener('webkitbeginfullscreen', function() {
            unmuteVideoIfNotUserMuted(video);
            notifyNativeVideoPlaying();
          }, true);
        }
        if (!video.paused) {
          unmuteVideoIfNotUserMuted(video);
          notifyNativeVideoPlaying();
        }
        video.style.setProperty('z-index', '20', 'important');
        video.style.setProperty('filter', 'none', 'important');
        const vRect = video.getBoundingClientRect();
        let p = video.parentElement;
        for (let depth = 0; depth < 6 && p && p !== document.body && p !== document.documentElement; depth++) {
          p.style.setProperty('background', 'transparent', 'important');
          p.style.setProperty('background-color', 'transparent', 'important');
          p.style.setProperty('filter', 'none', 'important');
          const siblings = p.children;
          for (let i = 0; i < siblings.length; i++) {
            const sib = siblings[i];
            if (sib === video || sib.contains(video) || sib.tagName === 'BUTTON') continue;
            if (sib.querySelector('button, input[type="range"], .vjs-control-bar, .jw-controls, .brid-controls, [class*="control-bar"]')) {
              sib.style.setProperty('z-index', '30', 'important');
              continue;
            }
            const txt = (sib.innerText || '').trim();
            const hasPlayIcon = sib.querySelector('svg, img, button, [class*="play"]');
            const cs = getComputedStyle(sib);
            const bg = cs.backgroundColor || '';
            const isBlackCover = bg === 'rgb(0, 0, 0)' || bg === 'rgba(0, 0, 0, 1)' || bg === '#000000' || bg === 'black';
            const sRect = sib.getBoundingClientRect();
            const coversVideo = vRect.width > 40 && sRect.width >= vRect.width * 0.7 && sRect.height >= vRect.height * 0.7;
            if (!video.paused && coversVideo && (isBlackCover || (!txt && !hasPlayIcon))) {
              sib.style.setProperty('opacity', '0', 'important');
              sib.style.setProperty('background', 'transparent', 'important');
              sib.style.setProperty('pointer-events', 'none', 'important');
            } else if (!txt && !hasPlayIcon && (cs.position === 'absolute' || cs.position === 'fixed')) {
              sib.style.setProperty('pointer-events', 'none', 'important');
            }
          }
          p = p.parentElement;
        }
        if (!video.paused) {
          document.querySelectorAll('div, section, aside').forEach(function(el) {
            if (el.contains(video) || isHudOwnEl(el)) return;
            const cs = getComputedStyle(el);
            if (cs.position === 'fixed' && Number(cs.zIndex) >= 100) {
              const bg = cs.backgroundColor || '';
              if ((bg === 'rgb(0, 0, 0)' || bg === 'rgba(0, 0, 0, 1)') && (el.innerText || '').trim().length === 0 && !el.querySelector('video, img, iframe')) {
                el.style.setProperty('display', 'none', 'important');
                el.style.setProperty('pointer-events', 'none', 'important');
              }
            }
          });
        }
      } catch (e) {}
    }

    function sweepPageVideos() {
      try {
        const vids = document.querySelectorAll('video');
        for (let i = 0; i < vids.length; i++) {
          ensureVideoUsable(vids[i]);
        }
        const metas = document.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
        for (let m = 0; m < metas.length; m++) {
          __hudReportVideoUrl(metas[m].getAttribute('content'));
        }
      } catch (e) {}
    }

    document.addEventListener('click', function(e) {
      __hudResumeAudioContexts();
      try {
        const t = e.target;
        if (!t) return;
        const muteCtrl = t.closest && t.closest('[aria-label*="mute" i], [aria-label*="unmute" i], [aria-label*="zvuk" i], [class*="mute" i], .vjs-mute-control, .jw-icon-volume, .ytp-mute-button');
        const wrap = t.closest && t.closest('video, .video-js, .jwplayer, .plyr, .brid, [class*="player"], [id*="player"]');
        if (muteCtrl && wrap) {
          const v = wrap.tagName === 'VIDEO' ? wrap : wrap.querySelector('video');
          if (v) {
            setTimeout(function() {
              v.dataset.hudUserMuted = v.muted ? '1' : '0';
              if (!v.muted) {
                if (v.volume < 0.25) v.volume = 1.0;
                notifyNativeVideoPlaying();
              }
            }, 60);
          }
          return;
        }
        if (wrap) {
          const v = wrap.tagName === 'VIDEO' ? wrap : wrap.querySelector('video');
          if (v) {
            v.dataset.hudUserStarted = '1';
            v.dataset.hudUserMuted = '0';
            unmuteVideoIfNotUserMuted(v);
            notifyNativeVideoPlaying();
          }
        }
      } catch (err) {}
    }, true);

    document.addEventListener('touchend', __hudResumeAudioContexts, { capture: true, passive: true });

    document.addEventListener('fullscreenchange', function() {
      try {
        const vids = document.querySelectorAll('video');
        for (let i = 0; i < vids.length; i++) {
          unmuteVideoIfNotUserMuted(vids[i]);
        }
        notifyNativeVideoPlaying();
      } catch (e) {}
    }, true);

    document.addEventListener('DOMContentLoaded', sweepPageVideos, { once: true });
    window.addEventListener('load', sweepPageVideos, { once: true });
    setTimeout(sweepPageVideos, 800);
    setTimeout(sweepPageVideos, 2200);
    setTimeout(sweepPageVideos, 4500);
  }

  // ---------------------------------------------------------------------------
  // 3e. HIDE GOOGLE AI IN SEARCH RESULTS (AI OVERVIEW + AI MODE TAB)
  // ---------------------------------------------------------------------------
  const isGoogleSearchHost = /(^|\.)google\.[a-z.]+$/i.test(host);
  let hudHideGoogleAi = Boolean(cfg.hideGoogleAi) && isGoogleSearchHost && !isSubFrame;
  let googleAiObserver = null;

  function applyGoogleAiCss(enabled) {
    let st = document.getElementById('__hud_hide_google_ai_css');
    if (!enabled) {
      if (st) st.remove();
      document.querySelectorAll('[data-hud-gai-hidden="1"]').forEach(el => {
        el.style.removeProperty('display');
        el.removeAttribute('data-hud-gai-hidden');
      });
      return;
    }
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_hide_google_ai_css';
      st.textContent = [
        '#Odp5De',
        '[data-attrid="wa:/description"]',
        'div[jsname="N760b"]',
        'div.hdzaWe',
        '[data-udm="50"]',
        'a[href*="udm=50"]',
        'div[role="listitem"]:has(a[href*="udm=50"])',
        '[data-hud-gai-hidden="1"]'
      ].join(', ') + ' { display: none !important; }';
      (document.head || document.documentElement).appendChild(st);
    }
  }

  function sweepGoogleAiBlocks() {
    if (!hudHideGoogleAi || !document.body) return;
    try {
      const aiTitleRe = /^(ai overview|pregled uz ai|ai pregled|ai mode|ai način|generative ai|sažetak umjetne inteligencije)$/i;
      const headings = document.querySelectorAll('#rso h1, #rso h2, #rso [role="heading"], #center_col [role="heading"], .M8OgIe [role="heading"], [role="navigation"] a, [role="navigation"] [role="tab"]');
      for (let i = 0; i < headings.length; i++) {
        const h = headings[i];
        if (!h || h.getAttribute('data-hud-gai-checked') === '1') continue;
        h.setAttribute('data-hud-gai-checked', '1');
        const txt = (h.innerText || h.textContent || '').trim();
        if (txt && aiTitleRe.test(txt)) {
          const card = h.closest('#Odp5De, .M8OgIe, [data-hveid], [role="listitem"], div.g') || h.parentElement;
          if (card && card !== document.body && card.id !== 'rso' && card.id !== 'center_col') {
            card.setAttribute('data-hud-gai-hidden', '1');
            card.style.setProperty('display', 'none', 'important');
          }
        }
      }
    } catch (e) {}
  }

  window.__hudSetHideGoogleAi = function(enabled) {
    hudHideGoogleAi = Boolean(enabled) && isGoogleSearchHost && !isSubFrame;
    applyGoogleAiCss(hudHideGoogleAi);
    if (hudHideGoogleAi) {
      sweepGoogleAiBlocks();
      if (!googleAiObserver && document.body) {
        googleAiObserver = new MutationObserver(sweepGoogleAiBlocks);
        googleAiObserver.observe(document.body, { childList: true, subtree: true });
      }
    } else if (googleAiObserver) {
      googleAiObserver.disconnect();
      googleAiObserver = null;
    }
  };

  if (hudHideGoogleAi) {
    applyGoogleAiCss(true);
    document.addEventListener('DOMContentLoaded', function() {
      sweepGoogleAiBlocks();
      if (!googleAiObserver && document.body) {
        googleAiObserver = new MutationObserver(sweepGoogleAiBlocks);
        googleAiObserver.observe(document.body, { childList: true, subtree: true });
      }
    }, { once: true });
    window.addEventListener('load', sweepGoogleAiBlocks, { once: true });
  }

  // ---------------------------------------------------------------------------
  // 4. VIEWPORT-FIRST + GENERATIONAL-CACHE + SHADOW/IFRAME FORCE DARK (v11)
  //    - Zero white flash: darkens visible viewport first, then signals native cover
  //    - Zero scroll freeze: generational WeakMap skips processed nodes in O(1),
  //      offscreen & new scroll nodes process in 8ms/frame rAF chunks
  //    - Full applet coverage: handles Shadow DOM, same-origin iframes, cross-origin
  //      iframes (via document-start), and late-loaded CSS / hydrated widgets
  // ---------------------------------------------------------------------------
  const SKIP_TAGS = new Set([
    'SCRIPT', 'STYLE', 'LINK', 'META', 'NOSCRIPT', 'HEAD', 'TITLE',
    'IMG', 'VIDEO', 'AUDIO', 'PICTURE', 'SOURCE', 'CANVAS', 'SVG',
    'PATH', 'CIRCLE', 'RECT', 'POLYGON', 'LINE', 'G', 'DEFS', 'EMBED', 'OBJECT'
  ]);

  const CANVAS_TAGS = new Set(['HTML', 'BODY', 'MAIN', 'ARTICLE', 'SECTION']);
  const STRUCTURAL_TAGS = new Set([
    'HTML', 'BODY', 'MAIN', 'ARTICLE', 'SECTION', 'TABLE', 'THEAD', 'TBODY',
    'TFOOT', 'TR', 'TD', 'TH', 'UL', 'OL', 'LI', 'FORM', 'NAV', 'ASIDE', 'FOOTER'
  ]);
  const HEADING_OR_BODY_TAGS = new Set([
    'H1', 'H2', 'H3', 'H4', 'H5', 'H6', 'P', 'LI', 'TD', 'TH', 'DIV', 'SPAN',
    'LABEL', 'DT', 'DD', 'BLOCKQUOTE', 'STRONG', 'B', 'EM', 'I', 'SMALL',
    'BUTTON', 'TIME', 'CAPTION', 'FIGCAPTION', 'SUMMARY', 'MARK', 'CODE', 'PRE'
  ]);

  function rgbToHsl(r, g, b) {
    const rn = r / 255, gn = g / 255, bn = b / 255;
    const max = Math.max(rn, gn, bn);
    const min = Math.min(rn, gn, bn);
    const l = (max + min) / 2;
    let h = 0, s = 0;
    const d = max - min;
    if (d > 0) {
      s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
      if (max === rn) h = ((gn - bn) / d + (gn < bn ? 6 : 0)) / 6;
      else if (max === gn) h = ((bn - rn) / d + 2) / 6;
      else h = ((rn - gn) / d + 4) / 6;
    }
    return { h: h, s: s, l: l };
  }

  function hslToRgb(h, s, l) {
    function hue2rgb(p, q, t) {
      if (t < 0) t += 1;
      if (t > 1) t -= 1;
      if (t < 1 / 6) return p + (q - p) * 6 * t;
      if (t < 1 / 2) return q;
      if (t < 2 / 3) return p + (q - p) * (2 / 3 - t) * 6;
      return p;
    }
    let r, g, b;
    if (s === 0) {
      r = g = b = l;
    } else {
      const q = l < 0.5 ? l * (1 + s) : l + s - l * s;
      const p = 2 * l - q;
      r = hue2rgb(p, q, h + 1 / 3);
      g = hue2rgb(p, q, h);
      b = hue2rgb(p, q, h - 1 / 3);
    }
    return {
      r: Math.round(r * 255),
      g: Math.round(g * 255),
      b: Math.round(b * 255)
    };
  }

  function perceivedLum(r, g, b) {
    return 0.299 * r + 0.587 * g + 0.114 * b;
  }

  function parseRgba(str) {
    if (!str || str === 'transparent') return null;
    const m = str.match(/rgba?\(\s*([\d.]+)\s*,\s*([\d.]+)\s*,\s*([\d.]+)(?:\s*,\s*([\d.]+))?\s*\)/i);
    if (!m) return null;
    const r = parseFloat(m[1]);
    const g = parseFloat(m[2]);
    const b = parseFloat(m[3]);
    const a = m[4] !== undefined ? parseFloat(m[4]) : 1;
    if (isNaN(a) || a < 0.08) return null;
    const lum = perceivedLum(r, g, b);
    const minC = Math.min(r, g, b);
    const maxC = Math.max(r, g, b);
    const chroma = maxC - minC;
    const hsl = rgbToHsl(r, g, b);
    return { r: r, g: g, b: b, a: a, lum: lum, minC: minC, maxC: maxC, chroma: chroma, h: hsl.h, s: hsl.s, l: hsl.l };
  }

  let hudDarkBgStyle = cfg.darkBgStyle === 'black' ? 'black' : 'gray';

  function getBaseDarkCss() {
    const bgHex = hudDarkBgStyle === 'gray' ? '#16181c' : '#000000';
    const cardHex = hudDarkBgStyle === 'gray' ? '#1c1f24' : '#0e1013';
    const inpBg = hudDarkBgStyle === 'gray' ? '#23272e' : '#141619';
    return 'html, body { background-color: ' + bgHex + ' !important; color: #dde1e6; color-scheme: dark !important; }' +
      '#coral_thread, [id^="coral_thread"], [class*="coral-talk"], #disqus_thread, .fb-comments {' +
      ' background-color: ' + cardHex + ' !important; color: #dde1e6 !important; color-scheme: dark !important;' +
      ' --palette-background-body: ' + cardHex + ' !important;' +
      ' --palette-background-input: ' + inpBg + ' !important;' +
      ' --palette-text-primary: #dde1e6 !important;' +
      ' --palette-text-secondary: #a8aeb6 !important;' +
      ' --coral-palette-background-body: ' + cardHex + ' !important;' +
      ' --coral-palette-text-primary: #dde1e6 !important;' +
      '}' +
      '#coral_thread *, [id^="coral_thread"] *, [class*="coral-talk"] *, #disqus_thread *, .fb-comments * {' +
      ' color: #dde1e6 !important;' +
      '}' +
      'input:not([type="checkbox"]):not([type="radio"]):not([type="range"]), textarea, select { background-color: ' + inpBg + ' !important; color: #dde1e6 !important; border-color: #3a3f49 !important; }' +
      '::placeholder { color: #828891 !important; }';
  }

  function darkenLightBgColor(bg, tagName) {
    const isGray = hudDarkBgStyle === 'gray';
    if (CANVAS_TAGS.has(tagName) && bg.lum >= 232 && bg.chroma < 24) {
      return isGray ? '#16181c' : '#000000';
    }
    if (bg.chroma < 16) {
      if (isGray) {
        if (bg.lum >= 242) return '#1c1f24';
        if (bg.lum >= 215) return '#23272e';
        return '#2a2f38';
      }
      if (bg.lum >= 242) return '#080809';
      if (bg.lum >= 215) return '#111214';
      return '#17191c';
    }
    const darkL = isGray ? (bg.lum >= 225 ? 0.145 : 0.175) : (bg.lum >= 225 ? 0.095 : 0.125);
    const darkS = Math.min(bg.s * 0.45, 0.28);
    const rgb = hslToRgb(bg.h, darkS, darkL);
    return 'rgb(' + rgb.r + ',' + rgb.g + ',' + rgb.b + ')';
  }

  function boostTextToReadable(fg, minTargetLum) {
    const targetS = Math.min(fg.s, 0.72);
    let lo = Math.max(fg.l, 0.50);
    let hi = 0.90;
    let best = hslToRgb(fg.h, targetS, 0.76);
    for (let step = 0; step < 8; step++) {
      const mid = (lo + hi) / 2;
      const c = hslToRgb(fg.h, targetS, mid);
      const lum = perceivedLum(c.r, c.g, c.b);
      if (lum >= minTargetLum) {
        best = c;
        hi = mid;
      } else {
        lo = mid;
      }
    }
    if (fg.a < 0.99) {
      return 'rgba(' + best.r + ',' + best.g + ',' + best.b + ',' + fg.a.toFixed(2) + ')';
    }
    return 'rgb(' + best.r + ',' + best.g + ',' + best.b + ')';
  }

  function isBrightGradient(bgImg) {
    if (!bgImg || bgImg === 'none' || !/gradient\(/i.test(bgImg)) return false;
    const matches = bgImg.match(/rgba?\([^)]+\)/gi);
    if (!matches || matches.length === 0) return false;
    let lightStops = 0;
    let vividStops = 0;
    for (let i = 0; i < matches.length; i++) {
      const c = parseRgba(matches[i]);
      if (!c) continue;
      if (c.l > 0.68 || (c.lum > 175 && c.minC > 110)) lightStops++;
      else if (c.chroma >= 55 && c.l <= 0.60) vividStops++;
    }
    return lightStops > 0 && vividStops === 0;
  }

  function isPageAlreadyDark() {
    if (!document.body || document.body.children.length === 0) return false;
    const pre = document.getElementById('__hud_pre_dark');
    const fd = document.getElementById('__hud_force_dark');
    const et = document.getElementById('__hud_early_text');
    if (pre) pre.disabled = true;
    if (fd) fd.disabled = true;
    if (et) et.disabled = true;
    let dark = false;
    try {
      const metaCs = document.querySelector('meta[name="color-scheme"]');
      if (metaCs) {
        const content = (metaCs.getAttribute('content') || '').toLowerCase().trim();
        if (content === 'dark' || content === 'only dark') dark = true;
      }
      if (!dark) {
        const checkEls = [];
        if (document.body) checkEls.push(document.body);
        if (document.documentElement) checkEls.push(document.documentElement);
        const mainEl = document.querySelector('main, #app, #root, #cnt, #search, [role="main"], .app, .wrapper');
        if (mainEl) checkEls.push(mainEl);

        let foundBg = false;
        for (let i = 0; i < checkEls.length; i++) {
          const bg = parseRgba(getComputedStyle(checkEls[i]).backgroundColor);
          if (bg && bg.a >= 0.75) {
            dark = bg.lum < 115;
            foundBg = true;
            break;
          }
        }
        if (!foundBg && document.body) {
          const fg = parseRgba(getComputedStyle(document.body).color);
          if (fg && fg.lum > 200) dark = true;
        }
      }
    } catch (e) {}
    if (pre) pre.disabled = false;
    if (fd) fd.disabled = false;
    if (et) et.disabled = false;
    return dark;
  }

  function isHudOwnEl(el) {
    if (!el || el.nodeType !== 1) return false;
    if (el.id && el.id.startsWith('__hud_')) return true;
    return Boolean(el.closest && el.closest('[id^="__hud_"]'));
  }

  function saveOrigProp(el, prop, attrName) {
    if (!el.hasAttribute(attrName)) {
      el.setAttribute(attrName, el.style.getPropertyValue(prop) || '');
    }
  }

  function isPhotoBgElement(el, bgImg, cs) {
    if (!bgImg || bgImg === 'none' || bgImg.indexOf('url(') === -1) return false;
    if (STRUCTURAL_TAGS.has(el.tagName)) return false;
    try {
      const w = cs ? (parseFloat(cs.width) || 0) : 0;
      const h = cs ? (parseFloat(cs.height) || 0) : 0;
      return w >= 64 && h >= 42;
    } catch (e) {
      return false;
    }
  }

  function isVividBrandBackground(bg) {
    return bg.a >= 0.72 && bg.chroma >= 55 && bg.lum <= 155 && bg.l <= 0.56 && bg.minC < 120;
  }

  function isLightBackgroundToDarken(bg) {
    if (bg.lum > 160 && (bg.chroma < 42 || bg.l > 0.68 || bg.minC > 125)) return true;
    if (bg.chroma < 32 && bg.lum > 135) return true;
    return false;
  }

  function darkenNode(el, insideColoredAncestor) {
    if (!el || el.nodeType !== 1) return insideColoredAncestor;
    if (SKIP_TAGS.has(el.tagName) || el.tagName === 'IFRAME' || isHudOwnEl(el)) return insideColoredAncestor;

    let cs;
    try {
      cs = (el.ownerDocument && el.ownerDocument.defaultView ? el.ownerDocument.defaultView : window).getComputedStyle(el);
    } catch (e) {
      return insideColoredAncestor;
    }

    let isColoredBg = insideColoredAncestor;

    const bgImg = cs.backgroundImage || '';
    const hasPhotoBg = isPhotoBgElement(el, bgImg, cs);
    const hasBrightGrad = !hasPhotoBg && isBrightGradient(bgImg);
    const bg = parseRgba(cs.backgroundColor);

    if (hasPhotoBg) {
      isColoredBg = true;
      el.setAttribute('data-hud-cbg', '1');
    } else if (hasBrightGrad) {
      isColoredBg = false;
      el.removeAttribute('data-hud-cbg');
      saveOrigProp(el, 'background-image', 'data-hud-obgi');
      saveOrigProp(el, 'background-color', 'data-hud-obg');
      el.style.setProperty('background-image', 'none', 'important');
      el.style.setProperty('background-color', hudDarkBgStyle === 'gray' ? '#1c1f24' : '#121417', 'important');
    } else if (bg) {
      if (isVividBrandBackground(bg)) {
        isColoredBg = true;
        el.setAttribute('data-hud-cbg', '1');
      } else if (isLightBackgroundToDarken(bg)) {
        if (bg.a >= 0.80) {
          isColoredBg = false;
          el.removeAttribute('data-hud-cbg');
          saveOrigProp(el, 'background-color', 'data-hud-obg');
          el.style.setProperty('background-color', darkenLightBgColor(bg, el.tagName), 'important');
        } else if (bg.a >= 0.42) {
          saveOrigProp(el, 'background-color', 'data-hud-obg');
          el.style.setProperty('background-color', 'rgba(24,27,32,' + bg.a.toFixed(2) + ')', 'important');
        }
      } else if (bg.lum < 65 && bg.a >= 0.85) {
        isColoredBg = false;
        el.removeAttribute('data-hud-cbg');
      }
    }

    if (!isColoredBg) {
      const fg = parseRgba(cs.color);
      if (fg) {
        const isLink = el.tagName === 'A' || Boolean(el.closest && el.closest('a'));
        if (fg.chroma < 44 && fg.lum < 170) {
          saveOrigProp(el, 'color', 'data-hud-ofg');
          const lightFg = fg.lum < 95 ? '#dde1e6' : '#a8aeb6';
          el.style.setProperty('color', lightFg, 'important');
          if (cs.textShadow && cs.textShadow !== 'none') {
            saveOrigProp(el, 'text-shadow', 'data-hud-ots');
            el.style.setProperty('text-shadow', 'none', 'important');
          }
        } else if (!isLink && HEADING_OR_BODY_TAGS.has(el.tagName) && fg.lum < 62 && fg.s < 0.75) {
          saveOrigProp(el, 'color', 'data-hud-ofg');
          el.style.setProperty('color', '#dde1e6', 'important');
          if (cs.textShadow && cs.textShadow !== 'none') {
            saveOrigProp(el, 'text-shadow', 'data-hud-ots');
            el.style.setProperty('text-shadow', 'none', 'important');
          }
        } else if (fg.lum < 176) {
          saveOrigProp(el, 'color', 'data-hud-ofg');
          el.style.setProperty('color', boostTextToReadable(fg, isLink ? 184 : 180), 'important');
          if (cs.textShadow && cs.textShadow !== 'none') {
            saveOrigProp(el, 'text-shadow', 'data-hud-ots');
            el.style.setProperty('text-shadow', 'none', 'important');
          }
        }
      }
    }

    if (!isColoredBg) {
      const bTopW = parseFloat(cs.borderTopWidth) || 0;
      const bBotW = parseFloat(cs.borderBottomWidth) || 0;
      const bLeftW = parseFloat(cs.borderLeftWidth) || 0;
      const bRightW = parseFloat(cs.borderRightWidth) || 0;
      if (bTopW > 0 || bBotW > 0 || bLeftW > 0 || bRightW > 0) {
        const bc = parseRgba(cs.borderTopColor) || parseRgba(cs.borderBottomColor) || parseRgba(cs.borderLeftColor);
        if (bc) {
          if (bc.lum > 165 && (bc.chroma < 38 || bc.l > 0.72)) {
            saveOrigProp(el, 'border-color', 'data-hud-obd');
            el.style.setProperty('border-color', '#343942', 'important');
          } else if (bc.chroma >= 28 && bc.lum < 75) {
            saveOrigProp(el, 'border-color', 'data-hud-obd');
            el.style.setProperty('border-color', boostTextToReadable(bc, 155), 'important');
          }
        }
      }
    }

    return isColoredBg;
  }

  let darkGenMap = new WeakMap();
  let hookedIframes = new WeakSet();
  let observedIframeDocs = new WeakSet();
  let currentDarkGen = 1;
  let darkQueue = [];
  let darkQueueIdx = 0;
  let darkQueueRaf = 0;

  function ensureEarlyTextStyle(doc) {
    if (!doc) return;
    const bgHex = hudDarkBgStyle === 'gray' ? '#16181c' : '#000000';
    const cardHex = hudDarkBgStyle === 'gray' ? '#1c1f24' : '#0e1013';
    let st = doc.getElementById('__hud_early_text');
    if (!st) {
      st = doc.createElement('style');
      st.id = '__hud_early_text';
      (doc.head || doc.documentElement).appendChild(st);
    }
    st.textContent =
      'html, body { background-color: ' + bgHex + ' !important; color: #dde1e6 !important; }' +
      'main:not([data-hud-obg]):not([data-hud-cbg]), section:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'article:not([data-hud-obg]):not([data-hud-cbg]), aside:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'footer:not([data-hud-obg]):not([data-hud-cbg]), nav:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'header:not([data-hud-obg]):not([data-hud-cbg]), form:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'fieldset:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'table:not([data-hud-obg]):not([data-hud-cbg]), tbody:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'thead:not([data-hud-obg]):not([data-hud-cbg]), tfoot:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'tr:not([data-hud-obg]):not([data-hud-cbg]), td:not([data-hud-obg]):not([data-hud-cbg]), ' +
      'th:not([data-hud-obg]):not([data-hud-cbg]), ' +
      '[class*="card" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="hero" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="article" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="box" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="content" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="wrapper" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="container" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture), ' +
      '[class*="item" i]:not([data-hud-obg]):not([data-hud-cbg]):not(img):not(picture) ' +
      '{ background-color: ' + cardHex + ' !important; }' +
      'body :not([data-hud-ofg]):not([data-hud-cbg]):not(svg):not(path):not(img):not(video) ' +
      '{ color: #dde1e6 !important; }';
  }

  function removeEarlyTextStyle(doc) {
    if (!doc) return;
    const st = doc.getElementById('__hud_early_text');
    if (st) st.remove();
  }

  function ensureBaseDarkStyleInDoc(doc) {
    if (!doc) return;
    let st = doc.getElementById('__hud_force_dark');
    if (!st) {
      st = doc.createElement('style');
      st.id = '__hud_force_dark';
      st.textContent = getBaseDarkCss();
      (doc.head || doc.documentElement).appendChild(st);
    }
    if (doc === document && (doc.readyState !== 'complete' || hasPendingStylesheets())) {
      ensureEarlyTextStyle(doc);
    }
  }

  function darkenSameOriginIframe(frameEl) {
    if (!hudDarkApplied || !frameEl || frameEl.getAttribute('data-hud-blocked-embed') === '1') return;
    try {
      const idoc = frameEl.contentDocument;
      if (!idoc || !idoc.body) return;
      ensureBaseDarkStyleInDoc(idoc);
      const ipre = idoc.getElementById('__hud_pre_dark');
      if (ipre) ipre.remove();
      enqueueDarkSubtree(idoc.body, false);
      if (!observedIframeDocs.has(idoc)) {
        observedIframeDocs.add(idoc);
        const io = new MutationObserver(function(muts) {
          if (!hudDarkApplied) return;
          for (let i = 0; i < muts.length; i++) {
            const added = muts[i].addedNodes;
            for (let j = 0; j < added.length; j++) {
              const n = added[j];
              if (n.nodeType === 1 && !SKIP_TAGS.has(n.tagName)) {
                enqueueDarkSubtree(n, false);
              }
            }
          }
        });
        io.observe(idoc.body, { childList: true, subtree: true });
      }
    } catch (e) {}
  }

  function hookIframeForDark(frameEl) {
    if (!frameEl || hookedIframes.has(frameEl)) return;
    hookedIframes.add(frameEl);
    frameEl.addEventListener('load', function() {
      if (!hudDarkApplied) return;
      currentDarkGen++;
      darkenSameOriginIframe(frameEl);
    });
  }

  const observedShadowRoots = new WeakSet();

  function styleAndObserveShadowRoot(sr) {
    if (!sr || !hudDarkApplied) return;
    const bgHex = hudDarkBgStyle === 'gray' ? '#16181c' : '#000000';
    const inpBg = hudDarkBgStyle === 'gray' ? '#23272e' : '#141619';
    try {
      let sst = sr.querySelector('#__hud_shadow_dark');
      if (!sst) {
        sst = document.createElement('style');
        sst.id = '__hud_shadow_dark';
        sr.appendChild(sst);
      }
      sst.textContent =
        ':host { color-scheme: dark !important; background-color: ' + bgHex + ' !important; color: #dde1e6 !important;' +
        ' --palette-background-body: ' + bgHex + ' !important; --palette-background-input: ' + inpBg + ' !important;' +
        ' --palette-text-primary: #dde1e6 !important; --palette-text-secondary: #a8aeb6 !important; }' +
        '*, *::before, *::after { color: #dde1e6 !important; }' +
        'a, a * { color: #93c5fd !important; }' +
        'input:not([type="checkbox"]):not([type="radio"]), textarea, select { background-color: ' + inpBg + ' !important; color: #dde1e6 !important; border-color: #3a3f49 !important; }';
    } catch (e) {}
    if (!observedShadowRoots.has(sr)) {
      observedShadowRoots.add(sr);
      try {
        let srRescanTimer = null;
        const sObs = new MutationObserver(function(muts) {
          if (!hudDarkApplied) return;
          let needsRescan = false;
          for (let i = 0; i < muts.length; i++) {
            const added = muts[i].addedNodes;
            for (let j = 0; j < added.length; j++) {
              const n = added[j];
              if (n.nodeType !== 1) continue;
              if (n.tagName === 'STYLE' || n.tagName === 'LINK') {
                needsRescan = true;
              } else if (!SKIP_TAGS.has(n.tagName)) {
                enqueueDarkSubtree(n, false);
              }
            }
          }
          if (needsRescan && !srRescanTimer) {
            srRescanTimer = setTimeout(function() {
              srRescanTimer = null;
              if (!hudDarkApplied || !sr.children) return;
              currentDarkGen++;
              for (let k = 0; k < sr.children.length; k++) {
                enqueueDarkSubtree(sr.children[k], false);
              }
            }, 40);
          }
        });
        sObs.observe(sr, { childList: true, subtree: true });
      } catch (e) {}
    }
  }

  function pushElementChildren(el, isColored, targetList) {
    // Open & Captured Shadow DOM support (Coral Talk comments / custom web components / poll applets)
    const sr = el.shadowRoot || __hudShadowRoots.get(el);
    if (sr) {
      styleAndObserveShadowRoot(sr);
      if (sr.children && sr.children.length > 0) {
        const sChildren = sr.children;
        for (let i = 0; i < sChildren.length; i++) {
          const ch = sChildren[i];
          if (ch && ch.nodeType === 1 && !SKIP_TAGS.has(ch.tagName)) {
            targetList.push([ch, isColored]);
          }
        }
      }
    }
    // Same-origin / srcdoc iframe support (inline interactive widgets / calculators)
    if (el.tagName === 'IFRAME' && el.getAttribute('data-hud-blocked-embed') !== '1') {
      hookIframeForDark(el);
      try {
        const idoc = el.contentDocument;
        if (idoc && idoc.body) {
          el.setAttribute('data-hud-same-origin-frame', '1');
          ensureBaseDarkStyleInDoc(idoc);
          const ipre = idoc.getElementById('__hud_pre_dark');
          if (ipre) ipre.remove();
          targetList.push([idoc.body, false]);
          darkenSameOriginIframe(el);
        }
      } catch (e) {}
      return;
    }
    const children = el.children;
    if (children && children.length > 0) {
      for (let i = 0; i < children.length; i++) {
        const ch = children[i];
        if (ch && ch.nodeType === 1 && !SKIP_TAGS.has(ch.tagName)) {
          targetList.push([ch, isColored]);
        }
      }
    }
  }

  function processDarkQueue() {
    darkQueueRaf = 0;
    if (!hudDarkApplied) {
      darkQueue = [];
      darkQueueIdx = 0;
      return;
    }
    if (performance.now() < hudScrollPauseUntil) {
      if (!hudScrollResumeTimer) {
        hudScrollResumeTimer = setTimeout(function() {
          hudScrollResumeTimer = null;
          if (hudDarkApplied && darkQueue.length > darkQueueIdx && !darkQueueRaf) {
            darkQueueRaf = requestAnimationFrame(processDarkQueue);
          }
        }, 170);
      }
      return;
    }
    const et = document.getElementById('__hud_early_text');
    const wasEtEnabled = Boolean(et && !et.disabled);
    if (wasEtEnabled) et.disabled = true;

    const t0 = performance.now();
    const budgetMs = 12;
    const gen = currentDarkGen;

    while (darkQueueIdx < darkQueue.length) {
      const item = darkQueue[darkQueueIdx++];
      const el = item[0];
      let inheritedColored = item[1];
      if (!el || !el.isConnected || el.nodeType !== 1) continue;
      if (SKIP_TAGS.has(el.tagName) || isHudOwnEl(el)) continue;

      let isColored = inheritedColored;
      if (el.tagName !== 'IFRAME') {
        if (darkGenMap.get(el) !== gen) {
          isColored = darkenNode(el, inheritedColored);
          darkGenMap.set(el, gen);
        } else if (el.getAttribute('data-hud-cbg') === '1') {
          isColored = true;
        }
      }

      pushElementChildren(el, isColored, darkQueue);

      if ((darkQueueIdx & 31) === 0 && (performance.now() - t0) >= budgetMs) {
        if (wasEtEnabled && (document.readyState !== 'complete' || hasPendingStylesheets())) et.disabled = false;
        darkQueueRaf = requestAnimationFrame(processDarkQueue);
        return;
      }
    }
    if (et) {
      if (document.readyState !== 'complete' || hasPendingStylesheets()) et.disabled = false;
      else et.remove();
    }
    darkQueue = [];
    darkQueueIdx = 0;
  }

  function darkenViewportFirst(maxMs) {
    if (!hudDarkApplied || !document.body) return true;
    const gen = currentDarkGen;
    const vh = (window.innerHeight || 820) + 320;
    const t0 = performance.now();
    const budget = maxMs || 95;

    // Disable temporary early-dark fallback CSS synchronously while measuring true original colors
    const et = document.getElementById('__hud_early_text');
    let keepEtAfter = (document.readyState !== 'complete' || hasPendingStylesheets());
    if (et) {
      et.disabled = true;
    }

    // PHASE 1: Recursively partition tall wrappers (including TABLE -> TBODY -> TR and deep SPA shells)
    // into viewport-visible vs offscreen/hidden subtrees so visible top cards & tables ALWAYS darken first!
    const vpQueue = [];
    darkenNode(document.body, false);
    darkGenMap.set(document.body, gen);

    function partitionForViewport(el, depth) {
      if (!el || el.nodeType !== 1 || SKIP_TAGS.has(el.tagName) || isHudOwnEl(el)) return;
      if (el.hidden) {
        darkQueue.push([el, false]);
        return;
      }
      let r = null;
      try { r = el.getBoundingClientRect(); } catch (e) {}
      if (r) {
        if (r.width === 0 && r.height === 0) {
          let csDisp = '';
          try { csDisp = getComputedStyle(el).display; } catch (e) {}
          if (csDisp === 'none') {
            darkQueue.push([el, false]);
            return;
          }
        }
        if (r.height > 0 && (r.top > vh || r.bottom < -180)) {
          darkQueue.push([el, false]);
          return;
        }
        // Descend through tall wrappers (including single-child TABLE -> TBODY or #root -> .page)
        const kids = el.children;
        const isContainerWrapper = kids && kids.length >= 1 && (r.height > vh * 1.1 || el.tagName === 'TABLE' || el.tagName === 'TBODY');
        if (depth < 9 && isContainerWrapper) {
          let isCol = false;
          if (darkGenMap.get(el) !== gen) {
            isCol = darkenNode(el, false);
            darkGenMap.set(el, gen);
          } else if (el.getAttribute('data-hud-cbg') === '1') {
            isCol = true;
          }
          if (isCol) {
            vpQueue.push([el, true]);
            return;
          }
          for (let k = 0; k < kids.length; k++) {
            partitionForViewport(kids[k], depth + 1);
          }
          return;
        }
      }
      vpQueue.push([el, false]);
    }

    const bodyChildren = document.body.children;
    for (let i = 0; i < bodyChildren.length; i++) {
      partitionForViewport(bodyChildren[i], 0);
    }

    // PHASE 2 (DARKEN VISIBLE VIEWPORT): Fast single-frame paint of every visible node
    let qi = 0;
    let vpSpilled = false;
    while (qi < vpQueue.length) {
      const item = vpQueue[qi++];
      const el = item[0];
      const inh = item[1];
      if (!el || !el.isConnected || el.nodeType !== 1) continue;
      if (SKIP_TAGS.has(el.tagName) || isHudOwnEl(el)) continue;

      let isCol = inh;
      if (el.tagName !== 'IFRAME') {
        if (darkGenMap.get(el) !== gen) {
          isCol = darkenNode(el, inh);
          darkGenMap.set(el, gen);
        } else if (el.getAttribute('data-hud-cbg') === '1') {
          isCol = true;
        }
      }

      pushElementChildren(el, isCol, vpQueue);

      if ((qi & 31) === 0 && (performance.now() - t0) >= budget) {
        vpSpilled = true;
        while (qi < vpQueue.length && darkQueue.length < 25000) {
          darkQueue.push(vpQueue[qi++]);
        }
        break;
      }
    }

    if (et) {
      if (keepEtAfter || vpSpilled) {
        et.disabled = false;
      } else {
        et.remove();
      }
    }

    if (darkQueue.length > darkQueueIdx && !darkQueueRaf) {
      darkQueueRaf = requestAnimationFrame(processDarkQueue);
    }
    return !vpSpilled;
  }

  let hudScrollPauseUntil = 0;
  let hudScrollResumeTimer = null;
  let hudScrollHooked = false;
  let hudScrollDarkTimer = null;
  function markHudUserScrolling() {
    hudScrollPauseUntil = performance.now() + 90;
    if (!hudScrollResumeTimer) {
      hudScrollResumeTimer = setTimeout(function() {
        hudScrollResumeTimer = null;
        if (hudDarkApplied && darkQueue.length > darkQueueIdx && !darkQueueRaf) {
          darkQueueRaf = requestAnimationFrame(processDarkQueue);
        }
      }, 95);
    }
    if (hudDarkApplied && !hudScrollDarkTimer) {
      hudScrollDarkTimer = setTimeout(function() {
        hudScrollDarkTimer = null;
        if (hudDarkApplied && document.body && typeof window.__hudRefreshDark === 'function') {
          window.__hudRefreshDark();
        }
      }, 60);
    }
  }
  function ensureHudScrollPauseHook() {
    if (hudScrollHooked) return;
    hudScrollHooked = true;
    try {
      window.addEventListener('scroll', markHudUserScrolling, { capture: true, passive: true });
      window.addEventListener('touchmove', markHudUserScrolling, { capture: true, passive: true });
    } catch (e) {}
  }

  function enqueueDarkSubtree(rootEl, inheritedColored) {
    if (!rootEl || rootEl.nodeType !== 1) return;
    if (SKIP_TAGS.has(rootEl.tagName) || isHudOwnEl(rootEl)) return;
    ensureHudScrollPauseHook();
    if (darkQueue.length > 8000) return;
    darkQueue.push([rootEl, Boolean(inheritedColored)]);
    if (!darkQueueRaf && performance.now() >= hudScrollPauseUntil) {
      darkQueueRaf = requestAnimationFrame(processDarkQueue);
    }
  }

  window.__hudEnqueueShadow = function(sr) {
    if (!hudDarkApplied || !sr) return;
    styleAndObserveShadowRoot(sr);
    if (sr.children) {
      for (let i = 0; i < sr.children.length; i++) {
        enqueueDarkSubtree(sr.children[i], false);
      }
    }
  };

  function cancelDarkQueue() {
    if (darkQueueRaf) {
      cancelAnimationFrame(darkQueueRaf);
      darkQueueRaf = 0;
    }
    darkQueue = [];
    darkQueueIdx = 0;
  }

  function restoreAllDarkenedNodes() {
    cancelDarkQueue();
    darkGenMap = new WeakMap();
    document.querySelectorAll('[data-hud-obg]').forEach(el => {
      const orig = el.getAttribute('data-hud-obg');
      if (orig) el.style.setProperty('background-color', orig);
      else el.style.removeProperty('background-color');
      el.removeAttribute('data-hud-obg');
    });
    document.querySelectorAll('[data-hud-obgi]').forEach(el => {
      const orig = el.getAttribute('data-hud-obgi');
      if (orig) el.style.setProperty('background-image', orig);
      else el.style.removeProperty('background-image');
      el.removeAttribute('data-hud-obgi');
    });
    document.querySelectorAll('[data-hud-ofg]').forEach(el => {
      const orig = el.getAttribute('data-hud-ofg');
      if (orig) el.style.setProperty('color', orig);
      else el.style.removeProperty('color');
      el.removeAttribute('data-hud-ofg');
    });
    document.querySelectorAll('[data-hud-ots]').forEach(el => {
      const orig = el.getAttribute('data-hud-ots');
      if (orig) el.style.setProperty('text-shadow', orig);
      else el.style.removeProperty('text-shadow');
      el.removeAttribute('data-hud-ots');
    });
    document.querySelectorAll('[data-hud-obd]').forEach(el => {
      const orig = el.getAttribute('data-hud-obd');
      if (orig) el.style.setProperty('border-color', orig);
      else el.style.removeProperty('border-color');
      el.removeAttribute('data-hud-obd');
    });
    document.querySelectorAll('[data-hud-cbg]').forEach(el => el.removeAttribute('data-hud-cbg'));
  }

  let hudDarkDesired = false;
  let hudDarkSmart = true;
  let hudDarkApplied = false;
  let darkObserver = null;
  let headObserver = null;
  let darkPendingNodes = new Set();
  let darkRafScheduled = false;
  let fullRescanTimer = null;
  let styleRescanCount = 0;
  let darkReadyNotified = false;
  const darkInitTimestamp = performance.now();
  const hookedStylesheets = new WeakSet();

  function hookStylesheetLink(linkEl) {
    if (!linkEl || linkEl.tagName !== 'LINK' || hookedStylesheets.has(linkEl)) return;
    const rel = (linkEl.rel || '').toLowerCase();
    const asAttr = (linkEl.getAttribute('as') || '').toLowerCase();
    if (rel !== 'stylesheet' && !(rel === 'preload' && asAttr === 'style')) return;
    hookedStylesheets.add(linkEl);
    const onCssDone = function() {
      if (!hudDarkDesired || isInternal) return;
      const doRescan = function() {
        if (!hudDarkDesired || isInternal || !document.body) return;
        if (hudDarkApplied) {
          bumpDarkGenAndRescan(110, document.readyState !== 'loading' && !hasPendingStylesheets());
        } else {
          window.__hudRefreshDark();
        }
      };
      doRescan();
      setTimeout(doRescan, 0);
    };
    linkEl.addEventListener('load', onCssDone, { once: true });
    linkEl.addEventListener('error', onCssDone, { once: true });
  }

  function hasPendingStylesheets() {
    if ((performance.now() - darkInitTimestamp) > 1150) return false;
    try {
      const links = document.querySelectorAll('link[rel="stylesheet"], link[rel="preload"][as="style"]');
      let pending = false;
      for (let i = 0; i < links.length; i++) {
        const lk = links[i];
        if (!lk || !lk.href || lk.disabled) continue;
        hookStylesheetLink(lk);
        const rel = (lk.rel || '').toLowerCase();
        const media = (lk.getAttribute('media') || '').toLowerCase().trim();
        if (rel === 'preload') {
          pending = true;
        } else if (media === 'print' && lk.hasAttribute('onload')) {
          pending = true;
        } else if (!lk.sheet) {
          pending = true;
        }
      }
      return pending;
    } catch (e) {
      return false;
    }
  }

  function removePreDarkShield() {
    const pre = document.getElementById('__hud_pre_dark');
    if (pre) pre.remove();
  }

  function notifyNativeDarkReady(forceNotify) {
    if (isSubFrame) return;
    if (darkReadyNotified && !forceNotify) return;
    darkReadyNotified = true;
    // Wait 2 rAFs so Chromium rasterizes & swaps the darkened GPU frame before native pageCoverView hides!
    requestAnimationFrame(function() {
      requestAnimationFrame(function() {
        try {
          if (window.HudBridge && typeof window.HudBridge.onDarkReady === 'function') {
            window.HudBridge.onDarkReady();
          }
        } catch (e) {}
      });
    });
  }

  function bumpDarkGenAndRescan(viewportBudgetMs, allowReveal) {
    if (!hudDarkApplied || !document.body) return;
    currentDarkGen++;
    cancelDarkQueue();
    ensureBaseDarkStyleInDoc(document);
    const vpDone = darkenViewportFirst(viewportBudgetMs || (allowReveal ? 120 : 45));
    startDarkObserver();
    if (allowReveal && vpDone) {
      removePreDarkShield();
      notifyNativeDarkReady(false);
    }
  }

  function scheduleStyleRescan(immediate) {
    if (!hudDarkDesired || isInternal) return;
    if (styleRescanCount >= 35) return;
    if (immediate && hudDarkApplied && document.body) {
      styleRescanCount++;
      const domReady = document.readyState !== 'loading';
      const cssReady = !hasPendingStylesheets();
      bumpDarkGenAndRescan(95, domReady && cssReady);
      return;
    }
    if (fullRescanTimer) return;
    styleRescanCount++;
    fullRescanTimer = setTimeout(function() {
      fullRescanTimer = null;
      const domReady = document.readyState !== 'loading';
      const cssReady = !hasPendingStylesheets();
      if (hudDarkApplied && document.body) {
        bumpDarkGenAndRescan(95, domReady && cssReady);
      } else if (hudDarkDesired && document.body && domReady) {
        window.__hudRefreshDark();
      }
    }, 0);
  }

  function flushDarkPending() {
    darkRafScheduled = false;
    if (!hudDarkApplied) {
      darkPendingNodes.clear();
      return;
    }
    const batch = Array.from(darkPendingNodes);
    darkPendingNodes.clear();
    const gen = currentDarkGen;
    for (let i = 0; i < batch.length; i++) {
      const node = batch[i];
      if (!node || !node.isConnected) continue;
      if (node.tagName === 'STYLE' || (node.tagName === 'LINK' && ((node.rel || '').toLowerCase() === 'stylesheet' || (node.rel || '').toLowerCase() === 'preload'))) {
        if (node.tagName === 'LINK') {
          hookStylesheetLink(node);
        }
        scheduleStyleRescan(true);
        continue;
      }
      if (node.tagName !== 'IFRAME' && darkGenMap.get(node) === gen) continue;
      const inColored = Boolean(node.parentElement && node.parentElement.closest && node.parentElement.closest('[data-hud-cbg="1"]'));
      enqueueDarkSubtree(node, inColored);
    }
  }

  function startDarkObserver() {
    if (!darkObserver && document.body) {
      darkObserver = new MutationObserver(function(mutations) {
        if (!hudDarkApplied) return;
        const gen = currentDarkGen;
        let rootClassChanged = false;
        for (let i = 0; i < mutations.length; i++) {
          const m = mutations[i];
          if (m.type === 'attributes') {
            if (m.target === document.body) {
              rootClassChanged = true;
            }
            continue;
          }
          const added = m.addedNodes;
          for (let j = 0; j < added.length; j++) {
            const n = added[j];
            if (n.nodeType === 1 && !SKIP_TAGS.has(n.tagName) && (n.tagName === 'IFRAME' || darkGenMap.get(n) !== gen)) {
              darkPendingNodes.add(n);
            }
          }
        }
        if (rootClassChanged) {
          scheduleStyleRescan(false);
        }
        if (darkPendingNodes.size > 0 && !darkRafScheduled) {
          darkRafScheduled = true;
          requestAnimationFrame(flushDarkPending);
        }
      });
      darkObserver.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['class'] });
    }
    try {
      const existingLinks = document.querySelectorAll('link[rel="stylesheet"], link[rel="preload"][as="style"]');
      for (let li = 0; li < existingLinks.length; li++) {
        hookStylesheetLink(existingLinks[li]);
      }
    } catch (e) {}
    if (!headObserver && document.documentElement) {
      headObserver = new MutationObserver(function(mutations) {
        if (!hudDarkDesired || styleRescanCount >= 35) return;
        let triggerNow = false;
        for (let i = 0; i < mutations.length; i++) {
          const m = mutations[i];
          if (m.type === 'attributes') {
            const t = m.target;
            if (t && !isHudOwnEl(t) && (t.tagName === 'LINK' || t.tagName === 'STYLE' || t === document.documentElement)) {
              if (t.tagName === 'LINK') hookStylesheetLink(t);
              triggerNow = true;
            }
            continue;
          }
          const added = m.addedNodes;
          for (let j = 0; j < added.length; j++) {
            const n = added[j];
            if (n.nodeType === 1 && !isHudOwnEl(n) && (n.tagName === 'STYLE' || n.tagName === 'LINK')) {
              if (n.tagName === 'LINK') hookStylesheetLink(n);
              triggerNow = true;
            }
          }
        }
        if (triggerNow) {
          scheduleStyleRescan(true);
        }
      });
      headObserver.observe(document.documentElement, {
        childList: true,
        subtree: true,
        attributes: true,
        attributeFilter: ['rel', 'media', 'disabled', 'href', 'class']
      });
    }
  }

  function stopDarkObserver() {
    if (darkObserver) {
      darkObserver.disconnect();
      darkObserver = null;
    }
    if (headObserver) {
      headObserver.disconnect();
      headObserver = null;
    }
    if (fullRescanTimer) {
      clearTimeout(fullRescanTimer);
      fullRescanTimer = null;
    }
    darkPendingNodes.clear();
  }


  function ensureCatalogFastDarkStyle(enabled) {
    let st = document.getElementById('__hud_catalog_dark_css');
    if (!enabled || isInternal || isSubFrame) {
      if (st) st.remove();
      return;
    }
    const isGray = hudDarkBgStyle === 'gray';
    const bgHex = isGray ? '#16181c' : '#000000';
    const cardHex = isGray ? '#1d2026' : '#0c0e11';
    const subHex = isGray ? '#242830' : '#14171c';
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_catalog_dark_css';
      (document.head || document.documentElement).appendChild(st);
    }
    st.textContent =
      '[class*="product" i][class*="grid" i], [class*="catalog" i], [class*="plp" i], [class*="grid-wrapper" i], [class*="list-view" i] {' +
      ' background-color: ' + bgHex + ' !important;' +
      '}' +
      '[class*="product-card" i], [class*="product-tile" i], [class*="grid-item" i], [class*="item-card" i], [data-testid*="product" i], article[class*="product" i], li[class*="product" i] {' +
      ' background-color: ' + cardHex + ' !important; color: #e2e6ec !important; border-color: #2f3540 !important;' +
      '}' +
      '[class*="product-card" i] a, [class*="product-tile" i] a, [class*="grid-item" i] a, [class*="product-card" i] [class*="title" i], [class*="product-card" i] [class*="price" i] {' +
      ' color: #e2e6ec !important;' +
      '}' +
      '[class*="product" i] picture, [class*="product" i] figure, [class*="product-image" i], [class*="tile" i] picture, [class*="grid-item" i] picture {' +
      ' background-color: ' + subHex + ' !important;' +
      '}' +
      '[class*="product-card" i] img, [class*="product-tile" i] img, [class*="grid-item" i] img, [class*="product-image" i] img, [data-testid*="product" i] img {' +
      ' background-color: ' + subHex + ' !important; filter: brightness(0.84) contrast(1.04) !important;' +
      '}';
  }

  window.__hudSetDarkStyle = function(styleName) {
    hudDarkBgStyle = styleName === 'black' ? 'black' : 'gray';
    ensureCatalogFastDarkStyle(hudDarkDesired);
    if (activeHudDarkRules.length > 0) applyDarkRules(activeHudDarkRules);
    if (hudDarkDesired && !isInternal) {
      window.__hudSetForceDark(true, hudDarkSmart);
    }
  };

  window.__hudSetForceDark = function(enabled, smartMode) {
    hudDarkDesired = Boolean(enabled);
    hudDarkSmart = smartMode !== false;
    styleRescanCount = 0;

    const existing = document.getElementById('__hud_force_dark');
    if (existing) existing.remove();
    stopDarkObserver();

    ensureCatalogFastDarkStyle(hudDarkDesired && !isInternal);
    if (!hudDarkDesired || isInternal) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      if (hudDarkApplied) {
        restoreAllDarkenedNodes();
        hudDarkApplied = false;
      }
      notifyNativeDarkReady();
      return 'off';
    }

    if (hudDarkApplied) {
      restoreAllDarkenedNodes();
      hudDarkApplied = false;
    }

    const domReady = document.readyState !== 'loading';

    if (domReady && document.body && document.body.children.length > 0 && hudDarkSmart && isPageAlreadyDark()) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady();
      return 'skipped_native_dark';
    }

    ensureBaseDarkStyleInDoc(document);
    hudDarkApplied = true;
    currentDarkGen++;

    startDarkObserver();
    const cssReady = !hasPendingStylesheets();
    if (domReady && cssReady && document.body && document.body.children.length > 0) {
      const vpDone = darkenViewportFirst(120);
      if (vpDone) {
        removePreDarkShield();
        notifyNativeDarkReady(false);
      }
    } else if (document.body) {
      // Still loading HTML or external stylesheets: darken visible nodes silently while keeping shield up!
      darkenViewportFirst(40);
    }
    return 'darkened';
  };

  window.__hudRefreshDark = function() {
    if (!isInternal && activeHudDarkRules.length > 0) {
      applyDarkRules(activeHudDarkRules);
    }
    if (!hudDarkDesired || isInternal || !document.body) return;
    const domReady = document.readyState !== 'loading';
    const cssReady = !hasPendingStylesheets();
    if (domReady && cssReady && hudDarkSmart && !hudDarkApplied && isPageAlreadyDark()) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady(false);
      return;
    }
    if (hudDarkApplied) {
      bumpDarkGenAndRescan(domReady ? 120 : 40, domReady && cssReady && document.body.children.length > 0);
    } else {
      window.__hudSetForceDark(true, hudDarkSmart);
    }
  };

  window.__hudFinishDarkAndReveal = function() {
    if (!isInternal && activeHudDarkRules.length > 0) {
      applyDarkRules(activeHudDarkRules);
    }
    if (hudHasActiveStylus) {
      ensureStylusAtEndOfDom();
    }
    if (!hudDarkDesired || isInternal || !document.body) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady(true);
      return;
    }
    if (hudDarkSmart && !hudDarkApplied && isPageAlreadyDark()) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady(true);
      return;
    }
    if (!hudDarkApplied) {
      ensureBaseDarkStyleInDoc(document);
      hudDarkApplied = true;
    }
    currentDarkGen++;
    cancelDarkQueue();
    ensureBaseDarkStyleInDoc(document);
    darkenViewportFirst(160);
    startDarkObserver();
    removePreDarkShield();
    notifyNativeDarkReady(true);
  };

  // Failsafe called by DOC_START_DARK_JS timer if a slow streaming page hasn't finished CSS yet
  window.__hudRevealDark = function() {
    if (hudDarkDesired && !isInternal && document.body) {
      if (hudDarkSmart && !hudDarkApplied && isPageAlreadyDark()) {
        removePreDarkShield();
        removeEarlyTextStyle(document);
        notifyNativeDarkReady(true);
        return;
      }
      if (!hudDarkApplied) {
        ensureBaseDarkStyleInDoc(document);
        hudDarkApplied = true;
      }
      currentDarkGen++;
      cancelDarkQueue();
      ensureBaseDarkStyleInDoc(document);
      darkenViewportFirst(140);
      startDarkObserver();
      removePreDarkShield();
      notifyNativeDarkReady(true);
    } else {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady(true);
    }
  };

  window.__hudOnCommitVisible = function() {
    if (!isInternal && activeHudDarkRules.length > 0) {
      applyDarkRules(activeHudDarkRules);
    }
    if (hudHasActiveStylus) {
      ensureStylusAtEndOfDom();
    }
    if (hudBlockEmbeds && document.body) {
      sweepBlockedEmbeds(document.body);
      startEmbedObserver();
    }
    if (!hudDarkDesired || isInternal) {
      if (!hudHasActiveStylus || document.readyState !== 'loading') {
        removePreDarkShield();
        removeEarlyTextStyle(document);
        notifyNativeDarkReady(false);
      }
      return;
    }
    if (document.body && document.body.children.length > 0) {
      if (!hudDarkApplied) {
        ensureBaseDarkStyleInDoc(document);
        hudDarkApplied = true;
      }
      const domReady = document.readyState !== 'loading';
      const cssReady = !hasPendingStylesheets();
      if (domReady && cssReady) {
        window.__hudRefreshDark();
      } else {
        // Keep shield up while stylesheets are still loading so white hero cards never flash!
        bumpDarkGenAndRescan(45, false);
      }
    }
  };

  const isVideoHost = /(^|\.)(youtube\.com|youtube-nocookie\.com|youtu\.be|vimeo\.com|dailymotion\.com|twitch\.tv|brid\.tv|jwplayer\.com|jwpcdn\.com|cloudflarestream\.com|videodelivery\.net)$/i.test(host);
  const isSocialOrPollHost = /(^|\.)(twitter\.com|x\.com|twimg\.com|instagram\.com|cdninstagram\.com|strawpoll\.com|apester\.com|datawrapper\.dwcdn\.net|flourish\.studio|typeform\.com|riddle\.com|opinionstage\.com|anketa|poll)$/i.test(host)
    || /anketa|poll|widget|embed/i.test(location.pathname || '');
  const shouldForceDarkHere = ((!hudHasActiveStylus && cfg.forceDark) || (isSubFrame && !isVideoHost && cfg.darkenSocialEmbeds !== false)) && !isInternal;

  const allowTwEmbed = Boolean(cfg.embedTwitter);
  const allowIgEmbed = Boolean(cfg.embedInstagram);
  const allowFbEmbed = Boolean(cfg.embedFacebook);
  const allowTtEmbed = Boolean(cfg.embedTiktok);

  function detectSocialPlatform(strOrEl) {
    let raw = '';
    if (!strOrEl) return '';
    if (typeof strOrEl === 'string') {
      raw = strOrEl;
    } else {
      try {
        raw = [
          strOrEl.className || '',
          strOrEl.id || '',
          strOrEl.getAttribute('src') || '',
          strOrEl.getAttribute('data-src') || '',
          strOrEl.getAttribute('data-href') || '',
          strOrEl.getAttribute('data-instgrm-permalink') || '',
          strOrEl.getAttribute('cite') || '',
          strOrEl.innerHTML ? strOrEl.innerHTML.slice(0, 400) : ''
        ].join(' ');
      } catch (e) {}
    }
    const low = raw.toLowerCase();
    if (/tiktok\.com|tiktok-embed|blockquote\.tiktok/i.test(low)) return 'tiktok';
    if (/instagram\.com|instgrm|instagram-media/i.test(low)) return 'instagram';
    if (/facebook\.com|fb-post|fb-video|fb_iframe_widget/i.test(low)) return 'facebook';
    if (/twitter\.com|x\.com|twimg\.com|twitter-tweet|twitter-video|twttr/i.test(low)) return 'twitter';
    return '';
  }

  function isPlatformEmbedAllowed(plat) {
    if (plat === 'twitter') return allowTwEmbed;
    if (plat === 'instagram') return allowIgEmbed;
    if (plat === 'facebook') return allowFbEmbed;
    if (plat === 'tiktok') return allowTtEmbed;
    return false;
  }

  function extractSocialPostUrl(el) {
    if (!el) return '';
    try {
      const instaPerm = el.getAttribute('data-instgrm-permalink');
      if (instaPerm && /^https?:\/\//i.test(instaPerm)) return instaPerm.split('?')[0];
      const dataHref = el.getAttribute('data-href');
      if (dataHref && /^https?:\/\//i.test(dataHref)) return dataHref.split('?')[0];
      const citeAttr = el.getAttribute('cite');
      if (citeAttr && /^https?:\/\//i.test(citeAttr)) return citeAttr.split('?')[0];
      if (el.querySelector) {
        const links = el.querySelectorAll('a[href]');
        for (let i = links.length - 1; i >= 0; i--) {
          const h = links[i].href || '';
          if (/^https?:\/\/(www\.)?(twitter\.com|x\.com)\/[^/]+\/status\/\d+/i.test(h)) return h.split('?')[0];
          if (/^https?:\/\/(www\.)?instagram\.com\/(p|reel|tv)\/[^/?#]+/i.test(h)) return h.split('?')[0];
          if (/^https?:\/\/(www\.)?(facebook\.com|fb\.watch)\//i.test(h)) return h.split('?')[0];
          if (/^https?:\/\/(www\.|vm\.|vt\.)?tiktok\.com\//i.test(h)) return h.split('?')[0];
        }
        if (links.length > 0 && /^https?:\/\//i.test(links[links.length - 1].href)) {
          return links[links.length - 1].href;
        }
      }
      if (el.tagName === 'IFRAME') {
        const src = el.getAttribute('src') || el.src || '';
        if (!src) return '';
        const u = new URL(src, location.href);
        if (/(twitter\.com|x\.com)$/i.test(u.hostname)) {
          const tweetId = u.searchParams.get('id') || (u.pathname.match(/\/status\/(\d+)/) || [])[1];
          const screenName = u.searchParams.get('screen_name') || 'i';
          if (tweetId) return 'https://x.com/' + screenName + '/status/' + tweetId;
          const rawU = u.searchParams.get('url');
          if (rawU && /^https?:\/\//i.test(rawU)) return rawU;
          return 'https://x.com';
        }
        if (/instagram\.com$/i.test(u.hostname)) {
          const m = u.pathname.match(/\/(p|reel|tv)\/([^/?#]+)/i);
          if (m) return 'https://www.instagram.com/' + m[1] + '/' + m[2] + '/';
          return 'https://www.instagram.com';
        }
        if (/facebook\.com$/i.test(u.hostname)) {
          const rawFb = u.searchParams.get('href');
          if (rawFb && /^https?:\/\//i.test(rawFb)) return rawFb;
          return 'https://www.facebook.com';
        }
        if (/tiktok\.com$/i.test(u.hostname)) {
          const m = u.pathname.match(/\/embed\/(v2|v3)?\/?(\d+)/i);
          if (m && m[2]) return 'https://www.tiktok.com/@/video/' + m[2];
          return 'https://www.tiktok.com';
        }
      }
    } catch (e) {}
    return '';
  }

  function extractSocialPostText(el) {
    if (!el) return '';
    try {
      const clone = el.cloneNode(true);
      clone.querySelectorAll('img, video, picture, source, svg, iframe, script, style').forEach(function(m) {
        m.remove();
      });
      const pNode = clone.querySelector('p');
      let rawTxt = pNode ? (pNode.innerText || pNode.textContent || '') : (clone.innerText || clone.textContent || '');
      rawTxt = rawTxt.replace(/\s+/g, ' ').trim();
      rawTxt = rawTxt.replace(/^(View this post on Instagram|A post shared by\s+[^—]+—?)\s*/i, '').trim();
      if (rawTxt.length > 420) rawTxt = rawTxt.slice(0, 417) + '…';
      return rawTxt;
    } catch (e) {
      return '';
    }
  }

  function stripAndReplaceSocialEmbeds() {
    if (isInternal || isSubFrame || !document.body) return;
    try {
      const blockedPlats = [];
      if (!allowTwEmbed) blockedPlats.push('twitter');
      if (!allowIgEmbed) blockedPlats.push('instagram');
      if (!allowFbEmbed) blockedPlats.push('facebook');
      if (!allowTtEmbed) blockedPlats.push('tiktok');
      if (blockedPlats.length === 0) return;

      if (!allowTwEmbed) {
        document.querySelectorAll('script[src*="platform.twitter.com/widgets.js"], script[src*="platform.x.com/widgets.js"]').forEach(function(sc) { sc.remove(); });
      }
      if (!allowIgEmbed) {
        document.querySelectorAll('script[src*="instagram.com/embed.js"]').forEach(function(sc) { sc.remove(); });
      }
      if (!allowFbEmbed) {
        document.querySelectorAll('script[src*="connect.facebook.net"]').forEach(function(sc) { sc.remove(); });
      }
      if (!allowTtEmbed) {
        document.querySelectorAll('script[src*="tiktok.com/embed.js"]').forEach(function(sc) { sc.remove(); });
      }

      const nodes = document.querySelectorAll(
        'blockquote.twitter-tweet, blockquote.twitter-video, blockquote.instagram-media, blockquote.tiktok-embed, ' +
        '.twitter-tweet, .twitter-tweet-rendered, .instagram-media, .instagram-media-rendered, .tiktok-embed, .fb-post, .fb-video, ' +
        '[data-twttr-rendered], [data-tweet-id], ' +
        'iframe[src*="twitter.com"], iframe[src*="x.com"], iframe[src*="twimg.com"], iframe[src*="instagram.com"], iframe[src*="facebook.com"], iframe[src*="tiktok.com"]'
      );

      for (let i = 0; i < nodes.length; i++) {
        const el = nodes[i];
        if (!el || !el.isConnected || isHudOwnEl(el)) continue;
        const outerWrap = el.closest
          ? (el.closest('.twitter-tweet-rendered, .twitter-tweet, .instagram-media-rendered, .instagram-media, .tiktok-embed, .fb-post, .fb-video, [data-twttr-rendered], [data-tweet-id]') || el)
          : el;
        if (!outerWrap || !outerWrap.isConnected) continue;

        const plat = detectSocialPlatform(outerWrap) || detectSocialPlatform(el);
        if (!plat || isPlatformEmbedAllowed(plat)) continue;

        const postUrl = extractSocialPostUrl(outerWrap) || extractSocialPostUrl(el);
        const postText = extractSocialPostText(outerWrap) || extractSocialPostText(el);

        const prevSib = outerWrap.previousElementSibling;
        if (prevSib && prevSib.id && prevSib.id.indexOf('__hud_social_link_') === 0) {
          prevSib.remove();
        }

        if (!postUrl && !postText) {
          outerWrap.remove();
          continue;
        }

        const platLabel = plat === 'instagram' ? 'Instagramu'
          : (plat === 'facebook' ? 'Facebooku'
          : (plat === 'tiktok' ? 'TikToku' : 'X / Twitter'));
        const card = document.createElement('div');
        card.id = '__hud_social_link_' + Date.now() + '_' + i;
        card.setAttribute('data-hud-social-card', '1');
        card.style.cssText =
          'display:block;width:100%;margin:10px 0;padding:11px 13px;' +
          'border-radius:12px;border:1px solid #303640;background:#1a1d23;color:#e2e6ec;' +
          'font-family:-apple-system,Roboto,sans-serif;box-sizing:border-box;clear:both;';

        if (postText) {
          const textDiv = document.createElement('div');
          textDiv.textContent = postText;
          textDiv.style.cssText =
            'font-size:13px;line-height:1.45;color:#e2e6ec;margin-bottom:' + (postUrl ? '8px' : '0') + ';' +
            'white-space:normal;word-break:break-word;';
          card.appendChild(textDiv);
        }

        if (postUrl) {
          const linkEl = document.createElement('a');
          linkEl.href = postUrl;
          linkEl.textContent = '↗ Otvori na ' + platLabel + ': ' + postUrl.replace(/^https?:\/\/(www\.)?/, '');
          linkEl.style.cssText =
            'display:block;font-size:12px;font-weight:700;color:#38bdf8;text-decoration:none;' +
            'white-space:normal;word-break:break-all;';
          linkEl.addEventListener('click', function(ev) {
            ev.preventDefault();
            ev.stopPropagation();
            try {
              if (pickerActive) {
                sessionStorage.setItem('__hud_reopen_picker_on_load', '1');
              }
              window.location.assign(postUrl);
            } catch (err) {
              try { window.location.href = postUrl; } catch (e2) {}
            }
          }, true);
          card.appendChild(linkEl);
        }

        if (outerWrap.parentNode) {
          outerWrap.parentNode.replaceChild(card, outerWrap);
        }
      }
    } catch (e) {}
  }

  if (!isInternal && !isSubFrame) {
    const hiddenSels = [];
    if (!allowTwEmbed) {
      hiddenSels.push('blockquote.twitter-tweet, blockquote.twitter-video, .twitter-tweet-rendered, iframe[src*="twitter.com"], iframe[src*="x.com"], iframe[src*="twimg.com"]');
    }
    if (!allowIgEmbed) {
      hiddenSels.push('blockquote.instagram-media, .instagram-media-rendered, iframe[src*="instagram.com"]');
    }
    if (!allowFbEmbed) {
      hiddenSels.push('.fb-post, .fb-video, iframe[src*="facebook.com"]');
    }
    if (!allowTtEmbed) {
      hiddenSels.push('blockquote.tiktok-embed, .tiktok-embed, iframe[src*="tiktok.com"]');
    }
    if (hiddenSels.length > 0) {
      let socialCss = document.getElementById('__hud_social_embed_strip_css');
      if (!socialCss) {
        socialCss = document.createElement('style');
        socialCss.id = '__hud_social_embed_strip_css';
        socialCss.textContent = hiddenSels.join(', ') + ' { display: none !important; }';
        (document.head || document.documentElement).appendChild(socialCss);
      }
    }
    document.addEventListener('DOMContentLoaded', stripAndReplaceSocialEmbeds, { once: true });
    window.addEventListener('load', function() {
      stripAndReplaceSocialEmbeds();
      setTimeout(stripAndReplaceSocialEmbeds, 600);
      setTimeout(stripAndReplaceSocialEmbeds, 1600);
      setTimeout(stripAndReplaceSocialEmbeds, 3200);
    }, { once: true });
    if (document.documentElement) {
      let socObsTimer = null;
      const socObs = new MutationObserver(function() {
        if (socObsTimer) return;
        socObsTimer = setTimeout(function() {
          socObsTimer = null;
          stripAndReplaceSocialEmbeds();
        }, 120);
      });
      socObs.observe(document.documentElement, { childList: true, subtree: true });
      setTimeout(function() { socObs.disconnect(); }, 20000);
    }
  }

  window.addEventListener('pageshow', function(ev) {
    try {
      if (hudDarkDesired && !isInternal && document.body) {
        if (typeof window.__hudRefreshDark === 'function') {
          window.__hudRefreshDark();
        } else if (typeof window.__hudSetForceDark === 'function') {
          window.__hudSetForceDark(true, hudDarkSmart);
        }
      }
    } catch (e) {}
  }, true);
  window.addEventListener('popstate', function() {
    try {
      if (hudDarkDesired && !isInternal && document.body && typeof window.__hudRefreshDark === 'function') {
        setTimeout(function() { window.__hudRefreshDark(); }, 20);
      }
    } catch (e) {}
  }, true);

  if (shouldForceDarkHere) {
    window.__hudSetForceDark(true, (isSubFrame || isSocialOrPollHost) ? false : (cfg.forceDarkSmart !== false));
    window.__hudStartColorPicker = function() {
    if (isInternal || isSubFrame) return;
    if (window.__hudColorPickerActive) return;
    window.__hudColorPickerActive = true;

    function rgbToHex(rgbStr) {
      if (!rgbStr) return null;
      var m = rgbStr.match(/rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)/i);
      if (!m) return null;
      var r = Math.max(0, Math.min(255, parseInt(m[1], 10)));
      var g = Math.max(0, Math.min(255, parseInt(m[2], 10)));
      var b = Math.max(0, Math.min(255, parseInt(m[3], 10)));
      return '#' + [r, g, b].map(function(x) {
        var h = x.toString(16);
        return h.length === 1 ? '0' + h : h;
      }).join('').toUpperCase();
    }

    function extractColorFromEl(el) {
      var cur = el;
      while (cur && cur !== document.documentElement) {
        var cs = window.getComputedStyle(cur);
        if (cs) {
          var fg = rgbToHex(cs.color);
          var bg = rgbToHex(cs.backgroundColor);
          if (fg && bg && bg !== '#000000' && bg !== '#FFFFFF') return fg;
          if (fg) return fg;
        }
        cur = cur.parentElement;
      }
      return '#38BDF8';
    }

    var banner = document.createElement('div');
    banner.id = '__hud_color_picker_banner';
    banner.textContent = '🎨 Tap any element to pick color (tap again or back to cancel)';
    banner.style.cssText = 'position:fixed;top:10px;left:50%;transform:translateX(-50%);z-index:2147483647;background:#181b20;color:#e2e8f0;border:1px solid #38bdf8;border-radius:10px;padding:7px 12px;font-size:12px;font-family:sans-serif;box-shadow:0 4px 16px rgba(0,0,0,0.45);pointer-events:auto;';
    (document.body || document.documentElement).appendChild(banner);

    function cleanup(pickedHex) {
      window.__hudColorPickerActive = false;
      document.removeEventListener('click', onPickClick, true);
      if (banner && banner.parentNode) banner.parentNode.removeChild(banner);
      if (pickedHex && window.HudBridge && typeof window.HudBridge.onColorPicked === 'function') {
        window.HudBridge.onColorPicked(pickedHex);
      }
    }

    function onPickClick(ev) {
      if (ev.target === banner) {
        ev.preventDefault();
        ev.stopPropagation();
        cleanup(null);
        return;
      }
      ev.preventDefault();
      ev.stopPropagation();
      var hex = extractColorFromEl(ev.target);
      cleanup(hex);
    }

    banner.addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      cleanup(null);
    }, true);

    document.addEventListener('click', onPickClick, true);
  };

  if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', function() {
        if (hudBlockEmbeds && document.body) {
          sweepBlockedEmbeds(document.body);
          startEmbedObserver();
        }
        window.__hudRefreshDark();
      }, { once: true });
    }
    window.addEventListener('load', function() {
      if (hudBlockEmbeds && document.body) sweepBlockedEmbeds(document.body);
      window.__hudFinishDarkAndReveal();
      setTimeout(function() {
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(60, true);
      }, 50);
      setTimeout(function() {
        if (hudBlockEmbeds && document.body) sweepBlockedEmbeds(document.body);
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(55, true);
      }, 180);
      setTimeout(function() {
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(45, true);
      }, 500);
      setTimeout(function() {
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(35, true);
      }, 1500);
    }, { once: true });
  } else if (!hudHasActiveStylus) {
    removePreDarkShield();
    notifyNativeDarkReady(false);
  }

  // Stop here inside sub-frames (iframes only run Force Dark!)
  if (isSubFrame) return;

  // ---------------------------------------------------------------------------
  // 5. CHUNKED STREAMING BLOB & DATA URL DOWNLOAD SUPPORT (NO UI FREEZE / CRASH)
  // ---------------------------------------------------------------------------
  const __hudBlobRegistry = new Map();
  let __hudLastAnchorDownloadName = '';

  try {
    if (!__hudIsStrictAntiTaintHost && window.URL && typeof window.URL.createObjectURL === 'function' && !window.__hudOrigCreateObjUrl) {
      window.__hudOrigCreateObjUrl = window.URL.createObjectURL.bind(window.URL);
      window.URL.createObjectURL = function(obj) {
        const u = window.__hudOrigCreateObjUrl(obj);
        if (obj instanceof Blob && typeof u === 'string') {
          __hudBlobRegistry.set(u, obj);
        }
        return u;
      };
    }
    if (!__hudIsStrictAntiTaintHost && window.HTMLAnchorElement && typeof window.HTMLAnchorElement.prototype.click === 'function' && !window.__hudOrigAnchorClick) {
      window.__hudOrigAnchorClick = window.HTMLAnchorElement.prototype.click;
      window.HTMLAnchorElement.prototype.click = function() {
        try {
          const href = this.getAttribute('href') || this.href || '';
          const dlAttr = this.getAttribute('download') || '';
          if (dlAttr) __hudLastAnchorDownloadName = dlAttr;
          if (href.startsWith('blob:') || (href.startsWith('data:') && this.hasAttribute('download'))) {
            const finalName = dlAttr || __hudLastAnchorDownloadName || 'download.pdf';
            window.__hudFetchBlobDownload(href, finalName);
            return;
          }
        } catch (e) {}
        return window.__hudOrigAnchorClick.apply(this, arguments);
      };
    }
  } catch (e) {}

  function __hudStreamBlobToNative(blob, filenameHint, mimeHint) {
    if (!blob || !window.HudBridge || typeof window.HudBridge.beginBlobDownload !== 'function') return;
    const dlId = 'dl_' + Date.now() + '_' + Math.random().toString(36).slice(2, 8);
    const mime = mimeHint || blob.type || 'application/pdf';
    let safeName = (filenameHint || 'download').trim();
    if (!/\.[a-z0-9]{2,5}$/i.test(safeName) && mime.indexOf('pdf') !== -1) {
      safeName += '.pdf';
    }
    try {
      window.HudBridge.beginBlobDownload(dlId, safeName, mime);
    } catch (e) {
      return;
    }

    const CHUNK_BYTES = 196608; // 192 KB raw -> ~262 KB base64 per call (safe under Binder limits)
    let offset = 0;

    function nextChunk() {
      if (offset >= blob.size) {
        try { window.HudBridge.finishBlobDownload(dlId); } catch (e) {}
        return;
      }
      const slice = blob.slice(offset, Math.min(blob.size, offset + CHUNK_BYTES));
      const reader = new FileReader();
      reader.onloadend = function() {
        if (typeof reader.result === 'string') {
          const comma = reader.result.indexOf(',');
          const b64 = comma >= 0 ? reader.result.slice(comma + 1) : reader.result;
          try {
            window.HudBridge.appendBlobChunk(dlId, b64);
          } catch (e) {
            try { window.HudBridge.abortBlobDownload(dlId); } catch (ex) {}
            return;
          }
        }
        offset += CHUNK_BYTES;
        setTimeout(nextChunk, 0);
      };
      reader.onerror = function() {
        try { window.HudBridge.abortBlobDownload(dlId); } catch (e) {}
      };
      reader.readAsDataURL(slice);
    }

    nextChunk();
  }

  window.__hudFetchBlobDownload = function(blobUrl, filenameHint) {
    try {
      const hint = filenameHint || __hudLastAnchorDownloadName || 'download.pdf';
      if (blobUrl && blobUrl.startsWith('data:')) {
        const comma = blobUrl.indexOf(',');
        if (comma >= 0) {
          const meta = blobUrl.slice(5, comma);
          const b64 = blobUrl.slice(comma + 1);
          const mime = meta.split(';')[0] || 'application/octet-stream';
          const binStr = atob(b64);
          const arr = new Uint8Array(binStr.length);
          for (let i = 0; i < binStr.length; i++) arr[i] = binStr.charCodeAt(i);
          __hudStreamBlobToNative(new Blob([arr], { type: mime }), hint, mime);
          return;
        }
      }
      const regBlob = __hudBlobRegistry.get(blobUrl);
      if (regBlob) {
        __hudStreamBlobToNative(regBlob, hint, regBlob.type);
        return;
      }
      fetch(blobUrl)
        .then(function(resp) { return resp.blob(); })
        .then(function(blob) {
          __hudStreamBlobToNative(blob, hint, blob.type);
        })
        .catch(function() {
          if (window.HudBridge && typeof window.HudBridge.showToast === 'function') {
            window.HudBridge.showToast('Failed to download blob file');
          }
        });
    } catch (e) {}
  };

  if (!isInternal) {
    document.addEventListener('click', function(e) {
      const a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
      if (!a) return;
      const href = a.getAttribute('href') || a.href || '';
      const dlName = a.getAttribute('download') || __hudLastAnchorDownloadName || 'download.pdf';
      if (href.startsWith('blob:')) {
        e.preventDefault();
        e.stopPropagation();
        window.__hudFetchBlobDownload(href, dlName);
      } else if (href.startsWith('data:') && a.hasAttribute('download')) {
        e.preventDefault();
        e.stopPropagation();
        window.__hudFetchBlobDownload(href, dlName);
      }
    }, true);
  }

  // ---------------------------------------------------------------------------
  // 6. CSS SELECTOR BUILDER + LONG-PRESS ELEMENT INSPECTOR + ALL IMAGES
  // ---------------------------------------------------------------------------
  function buildCssSelector(el) {
    if (!el || el === document.body || el === document.documentElement) return '';
    if (el.id && /^[a-zA-Z][\w-]{1,50}$/.test(el.id)) {
      return '#' + CSS.escape(el.id);
    }
    if (el.tagName === 'IFRAME' || el.tagName === 'EMBED' || el.tagName === 'OBJECT') {
      const tag = el.tagName.toLowerCase();
      const rawSrc = (el.getAttribute('src') || el.getAttribute('data-src') || el.getAttribute('data') || '').trim();
      if (rawSrc && /^https?:\/\//i.test(rawSrc)) {
        try {
          const u = new URL(rawSrc);
          const segs = u.pathname.split('/').filter(Boolean);
          const token = u.hostname + (segs.length > 0 ? ('/' + segs[0]) : '');
          if (token.length >= 4 && token.length <= 80 && !/["'\\]/.test(token)) {
            return tag + '[src*="' + token + '"]';
          }
        } catch (e) {}
      }
      const titleAttr = (el.getAttribute('title') || el.getAttribute('name') || '').trim();
      if (titleAttr && titleAttr.length >= 2 && titleAttr.length <= 60 && !/["'\\]/.test(titleAttr)) {
        const attrName = el.getAttribute('title') ? 'title' : 'name';
        return tag + '[' + attrName + '="' + titleAttr + '"]';
      }
    }
    const parts = [];
    let cur = el;
    let depth = 0;
    while (cur && cur.nodeType === 1 && cur !== document.body && cur !== document.documentElement && depth < 6) {
      let part = cur.tagName.toLowerCase();
      if (cur.id && /^[a-zA-Z][\w-]{1,50}$/.test(cur.id)) {
        parts.unshift('#' + CSS.escape(cur.id));
        break;
      }
      if (cur.classList && cur.classList.length > 0) {
        const cls = Array.from(cur.classList)
          .filter(c => c.length > 1 && c.length < 36 && !/^(active|open|show|visible|selected)$/i.test(c))
          .slice(0, 2);
        if (cls.length > 0) {
          part += '.' + cls.map(c => CSS.escape(c)).join('.');
        }
      }
      if (cur.parentElement) {
        const sameTag = Array.from(cur.parentElement.children).filter(ch => ch.tagName === cur.tagName);
        const idx = sameTag.indexOf(cur) + 1;
        if (sameTag.length > 1 || depth === 0) {
          part += ':nth-of-type(' + idx + ')';
        }
      }
      parts.unshift(part);
      cur = cur.parentElement;
      depth++;
    }
    return parts.join(' > ');
  }

  function findEnclosingArea(baseEl) {
    if (!baseEl) return null;
    const vh = window.innerHeight || 800;
    let cur = baseEl.parentElement;
    let best = baseEl;
    let steps = 0;
    while (cur && cur !== document.body && cur !== document.documentElement && steps < 5) {
      const r = cur.getBoundingClientRect();
      if (r.height > vh * 0.72) break;
      const tag = cur.tagName;
      if (tag === 'ARTICLE' || tag === 'LI' || tag === 'SECTION' || tag === 'FIGURE' || steps === 1) {
        best = cur;
        if (tag === 'ARTICLE' || tag === 'LI') break;
      }
      cur = cur.parentElement;
      steps++;
    }
    return best;
  }

  function extractBgImgUrl(el) {
    try {
      const bg = getComputedStyle(el).backgroundImage || '';
      const m = bg.match(/url\(\s*["']?(https?:\/\/[^"')]+)["']?\s*\)/i);
      return m ? m[1] : '';
    } catch (e) {
      return '';
    }
  }

  window.__hudInspectPoint = function(cssX, cssY) {
    try {
      const el = document.elementFromPoint(cssX, cssY);
      if (!el || isHudOwnEl(el)) return JSON.stringify({});

      let linkEl = el.closest ? el.closest('a[href]') : null;
      let imgEl = el.tagName === 'IMG' ? el : (el.closest ? el.closest('img') : null);
      if (!imgEl && el.querySelector) {
        const innerImg = el.querySelector('img');
        if (innerImg) {
          const ir = innerImg.getBoundingClientRect();
          if (cssX >= ir.left - 8 && cssX <= ir.right + 8 && cssY >= ir.top - 8 && cssY <= ir.bottom + 8) {
            imgEl = innerImg;
          }
        }
      }
      if (!linkEl && imgEl && imgEl.closest) {
        linkEl = imgEl.closest('a[href]');
      }
      if (!linkEl && (imgEl || el.tagName === 'IMG' || el.tagName === 'PICTURE' || el.tagName === 'FIGURE')) {
        let cur = (imgEl || el).parentElement;
        for (let depth = 0; depth < 3 && cur && cur !== document.body && cur !== document.documentElement; depth++) {
          const cr = cur.getBoundingClientRect();
          if (cr.height > 260) break;
          const cardLinks = cur.querySelectorAll('a[href]');
          const uniqueHrefs = new Set();
          let firstAnchor = null;
          for (let li = 0; li < cardLinks.length; li++) {
            const a = cardLinks[li];
            const h = (a.href || '').trim();
            if (h && /^https?:\/\//i.test(h)) {
              uniqueHrefs.add(h);
              if (!firstAnchor) firstAnchor = a;
            }
          }
          if (uniqueHrefs.size === 1 && firstAnchor) {
            linkEl = firstAnchor;
            break;
          }
          cur = cur.parentElement;
        }
      }

      let linkUrl = '';
      let linkText = '';
      let linkSelector = '';
      if (linkEl) {
        linkUrl = linkEl.href || '';
        linkText = (linkEl.innerText || linkEl.getAttribute('title') || linkEl.getAttribute('aria-label') || '').trim().replace(/\s+/g, ' ');
        linkSelector = buildCssSelector(linkEl);
      }

      let videoEl = el.tagName === 'VIDEO' ? el : (el.closest ? el.closest('video') : null);
      if (!videoEl && el.querySelector) {
        const innerVid = el.querySelector('video');
        if (innerVid) {
          const vr = innerVid.getBoundingClientRect();
          if (cssX >= vr.left - 12 && cssX <= vr.right + 12 && cssY >= vr.top - 12 && cssY <= vr.bottom + 12) {
            videoEl = innerVid;
          }
        }
      }
      if (!videoEl) {
        const vids = document.querySelectorAll('video');
        for (let vi = 0; vi < vids.length; vi++) {
          const vr = vids[vi].getBoundingClientRect();
          if (vr.width >= 40 && vr.height >= 40 && cssX >= vr.left && cssX <= vr.right && cssY >= vr.top && cssY <= vr.bottom) {
            videoEl = vids[vi];
            break;
          }
        }
      }

      let videoUrl = '';
      let videoSelector = '';
      if (videoEl) {
        videoUrl = (videoEl.currentSrc || videoEl.src || '').trim();
        if (!videoUrl) {
          const srcNode = videoEl.querySelector('source[src]');
          if (srcNode) videoUrl = (srcNode.src || srcNode.getAttribute('src') || '').trim();
        }
        if ((!videoUrl || videoUrl.startsWith('blob:')) && __hudDetectedVideoUrls.size > 0) {
          const arr = Array.from(__hudDetectedVideoUrls);
          videoUrl = arr[arr.length - 1];
        }
        videoSelector = buildCssSelector(videoEl);
      }

      let imageUrl = '';
      let imageAlt = '';
      let imageSelector = '';
      if (imgEl) {
        imageUrl = imgEl.currentSrc || imgEl.src || '';
        imageAlt = (imgEl.alt || imgEl.title || '').trim();
        imageSelector = buildCssSelector(imgEl);
      } else {
        let cur = el;
        for (let k = 0; k < 3 && cur && cur !== document.body; k++) {
          const bgUrl = extractBgImgUrl(cur);
          if (bgUrl) {
            imageUrl = bgUrl;
            imageSelector = buildCssSelector(cur);
            break;
          }
          cur = cur.parentElement;
        }
      }

      const anchorForArea = videoEl || linkEl || imgEl || el;
      const areaEl = findEnclosingArea(anchorForArea);
      const areaSelector = areaEl ? buildCssSelector(areaEl) : buildCssSelector(el);

      return JSON.stringify({
        linkUrl: linkUrl,
        linkText: linkText,
        linkSelector: linkSelector,
        imageUrl: imageUrl,
        imageAlt: imageAlt,
        imageSelector: imageSelector,
        videoUrl: videoUrl,
        videoSelector: videoSelector,
        areaSelector: areaSelector
      });
    } catch (e) {
      return JSON.stringify({});
    }
  };

  window.__hudGetAllVideos = function() {
    try {
      const seen = new Set();
      const out = [];
      function pushVid(u) {
        if (!u || typeof u !== 'string') return;
        u = u.trim();
        if (!u || seen.has(u)) return;
        if (/^https?:\/\//i.test(u) && !VIDEO_NOISE_RE.test(u)) {
          seen.add(u);
          out.push(u);
        }
      }
      __hudDetectedVideoUrls.forEach(u => pushVid(u));
      const vids = document.querySelectorAll('video');
      for (let i = 0; i < vids.length && out.length < 20; i++) {
        const v = vids[i];
        pushVid(v.currentSrc || v.src);
        const sources = v.querySelectorAll('source[src]');
        for (let j = 0; j < sources.length; j++) {
          pushVid(sources[j].src || sources[j].getAttribute('src'));
        }
      }
      const metas = document.querySelectorAll('meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"], meta[name="twitter:player:stream"]');
      for (let m = 0; m < metas.length; m++) {
        pushVid(metas[m].getAttribute('content'));
      }
      return JSON.stringify(out);
    } catch (e) {
      return '[]';
    }
  };

  window.__hudGetAllImages = function() {
    try {
      const seen = new Set();
      const out = [];
      const imgs = document.querySelectorAll('img');
      for (let i = 0; i < imgs.length && out.length < 40; i++) {
        const im = imgs[i];
        const src = im.currentSrc || im.src || '';
        if (!src || !/^https?:\/\//i.test(src) || seen.has(src)) continue;
        const nw = im.naturalWidth || 0;
        const nh = im.naturalHeight || 0;
        const r = im.getBoundingClientRect();
        if ((nw >= 120 && nh >= 120) || (r.width >= 100 && r.height >= 100)) {
          seen.add(src);
          out.push(src);
        }
      }
      return JSON.stringify(out);
    } catch (e) {
      return '[]';
    }
  };

  // ---------------------------------------------------------------------------
  // 7. BUILT-IN PASSWORD MANAGER (AUTO-DETECT SAVE + ONE-TAP AUTOFILL)
  // ---------------------------------------------------------------------------
  function setNativeInputValue(input, val) {
    if (!input) return;
    try {
      const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      setter.call(input, val);
    } catch (e) {
      input.value = val;
    }
    input.dispatchEvent(new Event('input', { bubbles: true }));
    input.dispatchEvent(new Event('change', { bubbles: true }));
  }

  function isVisibleInput(el) {
    if (!el || el.disabled || el.type === 'hidden') return false;
    const r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  }

  function findPasswordAndUserInputs(scope) {
    const root = scope || document;
    const passInputs = Array.from(root.querySelectorAll('input[type="password"]')).filter(isVisibleInput);
    if (passInputs.length === 0) return null;
    const passEl = passInputs[0];

    const form = passEl.form || passEl.closest('form') || document;
    const candidates = Array.from(form.querySelectorAll('input[type="email"], input[type="text"], input[type="tel"], input:not([type])'))
      .filter(el => isVisibleInput(el) && el !== passEl);

    let userEl = null;
    for (let i = 0; i < candidates.length; i++) {
      const el = candidates[i];
      const hint = ((el.name || '') + ' ' + (el.id || '') + ' ' + (el.autocomplete || '') + ' ' + (el.placeholder || '')).toLowerCase();
      if (/(user|mail|login|account|korisni|ime|phone|tel)/.test(hint)) {
        userEl = el;
        break;
      }
    }
    if (!userEl && candidates.length > 0) {
      const allInputs = Array.from(form.querySelectorAll('input')).filter(isVisibleInput);
      const pIdx = allInputs.indexOf(passEl);
      for (let i = pIdx - 1; i >= 0; i--) {
        const t = (allInputs[i].type || 'text').toLowerCase();
        if (t === 'text' || t === 'email' || t === 'tel') {
          userEl = allInputs[i];
          break;
        }
      }
      if (!userEl) userEl = candidates[0];
    }
    return { userEl: userEl, passEl: passEl };
  }

  window.__hudFillCredentials = function(username, password) {
    const pair = findPasswordAndUserInputs(document);
    if (!pair) return false;
    if (pair.userEl && username) setNativeInputValue(pair.userEl, username);
    if (pair.passEl && password) setNativeInputValue(pair.passEl, password);
    const btn = document.getElementById('__hud_autofill_btn');
    if (btn) btn.remove();
    return true;
  };

  let lastOfferedCred = '';
  function captureLoginAttempt(scope) {
    if (isInternal) return;
    const pair = findPasswordAndUserInputs(scope || document);
    if (!pair || !pair.passEl) return;
    const pass = (pair.passEl.value || '').trim();
    const user = pair.userEl ? (pair.userEl.value || '').trim() : '';
    if (pass.length < 2) return;
    const key = host + '|' + user + '|' + pass;
    if (key === lastOfferedCred) return;
    lastOfferedCred = key;
    if (window.HudBridge && typeof window.HudBridge.offerSavePassword === 'function') {
      try { window.HudBridge.offerSavePassword(host, user, pass); } catch (e) {}
    }
  }

  let autofillBtn = null;
  function checkAutofillPrompt() {
    if (isInternal) return;
    const pair = findPasswordAndUserInputs(document);
    if (!pair) {
      if (autofillBtn) { autofillBtn.remove(); autofillBtn = null; }
      return;
    }
    if (!window.HudBridge || typeof window.HudBridge.getCredentialsForHost !== 'function') return;
    try {
      const creds = JSON.parse(window.HudBridge.getCredentialsForHost(host));
      if (!Array.isArray(creds) || creds.length === 0) return;
      if (autofillBtn) return;

      autofillBtn = document.createElement('button');
      autofillBtn.id = '__hud_autofill_btn';
      autofillBtn.type = 'button';
      const label = creds.length === 1
        ? ('🔑 Fill (' + (creds[0].username || host).slice(0, 18) + ')')
        : ('🔑 Passwords (' + creds.length + ')');
      autofillBtn.textContent = label;
      autofillBtn.style.cssText =
        'position:fixed;left:14px;bottom:14px;z-index:2147483647;' +
        'height:36px;padding:0 14px;border-radius:999px;border:1px solid #c8ccd0;' +
        'background:#0a0a0a;color:#c8ccd0;font-family:-apple-system,Roboto,sans-serif;' +
        'font-size:12px;font-weight:800;box-shadow:0 8px 24px rgba(0,0,0,0.85);';
      autofillBtn.onclick = function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (creds.length === 1) {
          window.__hudFillCredentials(creds[0].username || '', creds[0].password || '');
        } else if (window.HudBridge && typeof window.HudBridge.openAutofillPicker === 'function') {
          window.HudBridge.openAutofillPicker(host);
        }
      };
      document.documentElement.appendChild(autofillBtn);
    } catch (e) {}
  }

  if (!isInternal) {
    document.addEventListener('submit', function(e) {
      captureLoginAttempt(e.target);
    }, true);

    document.addEventListener('click', function(e) {
      const btn = e.target && e.target.closest ? e.target.closest('button, input[type="submit"], [role="button"]') : null;
      if (btn) {
        setTimeout(function() { captureLoginAttempt(btn.form || document); }, 80);
      }
    }, true);

    setTimeout(checkAutofillPrompt, 700);
    setTimeout(checkAutofillPrompt, 2000);
  }

  // ---------------------------------------------------------------------------
  // 8. INTERACTIVE SELECTIVE ELEMENT BLOCKER (REDESIGNED SHADOW-DOM HUD)
  // ---------------------------------------------------------------------------
  let pickerActive = false;
  let pickedEl = null;
  let highlightedEl = null;
  let pickerHistoryStack = [];
  let pickerBar = null;
  let pickerShadow = null;
  let pickerCss = null;
  let pickerTouchX = 0;
  let pickerTouchY = 0;
  let pickerTouchMoved = false;
  let pickerLastTouchTs = 0;

  function pickerEl(id) {
    if (pickerShadow) return pickerShadow.getElementById(id);
    return document.getElementById(id);
  }

  function extractElementLinkUrl(el) {
    if (!el || el === document.body || el === document.documentElement) return '';
    try {
      if (el.tagName === 'A') {
        const rawHref = (el.getAttribute('href') || el.href || '').trim();
        if (rawHref && !rawHref.startsWith('#') && !/^javascript:/i.test(rawHref)) {
          return el.href || rawHref;
        }
      }
      const anc = el.closest ? el.closest('a[href]') : null;
      if (anc) {
        const rawAnc = (anc.getAttribute('href') || anc.href || '').trim();
        if (rawAnc && !rawAnc.startsWith('#') && !/^javascript:/i.test(rawAnc)) {
          return anc.href || rawAnc;
        }
      }
      const dataLink = el.getAttribute && (el.getAttribute('data-href') || el.getAttribute('data-url') || el.getAttribute('data-link'));
      if (dataLink && dataLink.trim()) {
        try {
          return new URL(dataLink.trim(), location.href).href;
        } catch (uErr) {
          return dataLink.trim();
        }
      }
      if ((el.tagName === 'IMG' || el.tagName === 'IFRAME' || el.tagName === 'VIDEO' || el.tagName === 'SOURCE') && el.src && /^https?:\/\//i.test(el.src)) {
        return el.src;
      }
      const innerA = el.querySelector ? el.querySelector('a[href]') : null;
      if (innerA) {
        const rawInner = (innerA.getAttribute('href') || innerA.href || '').trim();
        if (rawInner && !rawInner.startsWith('#') && !/^javascript:/i.test(rawInner)) {
          return innerA.href || rawInner;
        }
      }
    } catch (e) {}
    return '';
  }

  function clearPickedOutline() {
    if (highlightedEl) {
      try { highlightedEl.removeAttribute('data-hud-picked'); } catch (e) {}
      highlightedEl = null;
    }
    try {
      document.querySelectorAll('[data-hud-picked="1"]').forEach(function(el) {
        el.removeAttribute('data-hud-picked');
      });
    } catch (e) {}
  }

  function updatePickerHighlight() {
    clearPickedOutline();
    const blockBtn = pickerEl('__hp_block');
    const userBtn = pickerEl('__hp_user');
    const infoEl = pickerEl('__hud_picker_info');
    const dimsEl = pickerEl('__hud_picker_dims');

    if (blockBtn) {
      blockBtn.classList.toggle('has-target', Boolean(pickedEl && pickedEl.isConnected));
    }
    if (userBtn) {
      userBtn.style.opacity = '1';
    }
    if (!pickedEl || !pickedEl.isConnected) {
      if (infoEl) infoEl.textContent = 'Tap any element on page to select';
      if (dimsEl) {
        dimsEl.textContent = '';
        dimsEl.style.display = 'none';
      }
      return;
    }
    pickedEl.setAttribute('data-hud-picked', '1');
    highlightedEl = pickedEl;
    const r = pickedEl.getBoundingClientRect();

    if (infoEl) {
      const tagPrefix = pickedEl.tagName === 'IFRAME' ? '[APPLET] ' : '';
      const sel = tagPrefix + buildCssSelector(pickedEl);
      infoEl.textContent = sel.length > 44 ? (sel.slice(0, 44) + '…') : sel;
    }
    if (dimsEl) {
      dimsEl.textContent = Math.round(r.width) + '×' + Math.round(r.height);
      dimsEl.style.display = 'inline-flex';
    }
  }

  function findAppletAtPoint(x, y) {
    let best = null;
    let bestArea = Infinity;
    try {
      const frames = document.querySelectorAll('iframe, embed, object, applet');
      for (let i = 0; i < frames.length; i++) {
        const fr = frames[i];
        if (!fr || isHudOwnEl(fr)) continue;
        const r = fr.getBoundingClientRect();
        if (r.width < 12 || r.height < 12) continue;
        if (x >= r.left && x <= r.right && y >= r.top && y <= r.bottom) {
          const area = r.width * r.height;
          if (area < bestArea) {
            bestArea = area;
            best = fr;
          }
        }
      }
    } catch (e) {}
    return best;
  }

  function pickElementAt(clientX, clientY) {
    if (!pickerActive) return;
    pickerHistoryStack = [];
    const appletHit = findAppletAtPoint(clientX, clientY);
    if (appletHit) {
      pickedEl = appletHit;
      updatePickerHighlight();
      return;
    }
    let hit = null;
    try {
      hit = document.elementFromPoint(clientX, clientY);
    } catch (e) {}
    if (hit && !isHudOwnEl(hit) && hit !== document.body && hit !== document.documentElement) {
      pickedEl = hit;
      updatePickerHighlight();
    }
  }

  function isPickerBarTarget(target) {
    if (!target) return false;
    if (pickerBar && (target === pickerBar || pickerBar.contains(target))) return true;
    if (pickerShadow && target.getRootNode && target.getRootNode() === pickerShadow) return true;
    const modal = document.getElementById('__hp_user_editor_modal');
    if (modal && (target === modal || modal.contains(target))) return true;
    return false;
  }

  function onPickerDocTouchStart(e) {
    if (!pickerActive || isPickerBarTarget(e.target)) return;
    if (e.touches && e.touches.length === 1) {
      pickerTouchX = e.touches[0].clientX;
      pickerTouchY = e.touches[0].clientY;
      pickerTouchMoved = false;
    }
  }

  function onPickerDocTouchMove(e) {
    if (!pickerActive || !e.touches || e.touches.length !== 1) return;
    if (Math.abs(e.touches[0].clientX - pickerTouchX) > 12 || Math.abs(e.touches[0].clientY - pickerTouchY) > 12) {
      pickerTouchMoved = true;
    }
  }

  function onPickerDocTouchEnd(e) {
    if (!pickerActive || isPickerBarTarget(e.target)) return;
    if (pickerTouchMoved) return;
    if (e.changedTouches && e.changedTouches.length > 0) {
      e.preventDefault();
      e.stopPropagation();
      e.stopImmediatePropagation();
      pickerLastTouchTs = Date.now();
      pickElementAt(e.changedTouches[0].clientX, e.changedTouches[0].clientY);
    }
  }

  function onPickerDocSuppress(e) {
    if (!pickerActive || isPickerBarTarget(e.target)) return;
    e.preventDefault();
    e.stopPropagation();
    e.stopImmediatePropagation();
  }

  function onPickerDocClick(e) {
    if (!pickerActive || isPickerBarTarget(e.target)) return;
    e.preventDefault();
    e.stopPropagation();
    e.stopImmediatePropagation();
    if (Date.now() - pickerLastTouchTs < 600) return;
    pickElementAt(e.clientX, e.clientY);
  }

  function onPickerScroll() {
    if (pickerActive && pickedEl) updatePickerHighlight();
  }

  window.__hudStopPicker = function() {
    pickerActive = false;
    pickedEl = null;
    pickerHistoryStack = [];
    clearPickedOutline();
    document.removeEventListener('touchstart', onPickerDocTouchStart, true);
    document.removeEventListener('touchmove', onPickerDocTouchMove, true);
    document.removeEventListener('touchend', onPickerDocTouchEnd, true);
    document.removeEventListener('pointerdown', onPickerDocSuppress, true);
    document.removeEventListener('pointerup', onPickerDocSuppress, true);
    document.removeEventListener('mousedown', onPickerDocSuppress, true);
    document.removeEventListener('mouseup', onPickerDocSuppress, true);
    document.removeEventListener('click', onPickerDocClick, true);
    window.removeEventListener('scroll', onPickerScroll, true);
    if (pickerBar && typeof pickerBar.__hudCleanupDrag === 'function') {
      try { pickerBar.__hudCleanupDrag(); } catch (e) {}
    }
    if (pickerCss) { pickerCss.remove(); pickerCss = null; }
    if (pickerBar) { pickerBar.remove(); pickerBar = null; }
    pickerShadow = null;
    try {
      if (window.HudBridge && typeof window.HudBridge.onPickerClosed === 'function') {
        window.HudBridge.onPickerClosed(host);
      }
    } catch (e) {}
  };

  if (!isInternal) {
    try {
      if (sessionStorage.getItem('__hud_reopen_picker_on_load') === '1') {
        sessionStorage.removeItem('__hud_reopen_picker_on_load');
        setTimeout(function() {
          if (typeof window.__hudStartPicker === 'function') {
            window.__hudStartPicker();
          }
        }, 120);
      }
    } catch (e) {}
  }

  window.__hudStartPicker = function() {
    if (isInternal) return;
    if (pickerActive) { window.__hudStopPicker(); return; }
    pickerActive = true;
    pickedEl = null;
    pickerHistoryStack = [];

    pickerCss = document.createElement('style');
    pickerCss.id = '__hud_picker_css';
    pickerCss.textContent =
      'iframe, embed, object, applet, video, canvas {' +
      ' pointer-events: none !important;' +
      ' outline: 1px dashed rgba(239, 68, 68, 0.55) !important;' +
      '}\n' +
      '[data-hud-picked="1"] {' +
      ' outline: 2.5px solid #ef4444 !important;' +
      ' outline-offset: -2.5px !important;' +
      ' box-shadow: inset 0 0 0 2.5px #ef4444, inset 0 0 0 9999px rgba(239, 68, 68, 0.10) !important;' +
      '}\n' +
      '#__hud_picker_bar {' +
      ' all: initial !important;' +
      ' position: fixed !important;' +
      ' top: 10px !important;' +
      ' left: 10px !important;' +
      ' width: calc(100vw - 20px) !important;' +
      ' max-width: 520px !important;' +
      ' z-index: 2147483647 !important;' +
      ' display: block !important;' +
      ' background: transparent !important;' +
      ' border: none !important;' +
      ' margin: 0 !important;' +
      ' padding: 0 !important;' +
      ' pointer-events: auto !important;' +
      '}';
    (document.head || document.documentElement).appendChild(pickerCss);

    pickerBar = document.createElement('div');
    pickerBar.id = '__hud_picker_bar';

    let mountRoot = null;
    try {
      pickerShadow = pickerBar.attachShadow({ mode: 'open' });
      mountRoot = pickerShadow;
    } catch (e) {
      pickerShadow = null;
      mountRoot = pickerBar;
    }

    const shadowStyle = document.createElement('style');
    shadowStyle.textContent =
      '*, *::before, *::after { box-sizing: border-box; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }' +
      '.hp-panel {' +
      '  background: rgba(20, 23, 29, 0.97);' +
      '  border: 1px solid #2c3240;' +
      '  border-radius: 20px;' +
      '  padding: 6px 12px 12px 12px;' +
      '  color: #e5e7eb;' +
      '  box-shadow: 0 16px 38px rgba(0, 0, 0, 0.72), 0 0 0 1px rgba(255, 255, 255, 0.03) inset;' +
      '  cursor: grab;' +
      '  user-select: none;' +
      '  -webkit-user-select: none;' +
      '}' +
      '.hp-handle-wrap { display: flex; justify-content: center; padding: 2px 0 8px 0; cursor: grab; }' +
      '.hp-handle-pill { width: 38px; height: 4px; border-radius: 99px; background: #363e4d; }' +
      '.hp-header { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 8px; }' +
      '.hp-title-wrap { display: flex; align-items: center; gap: 7px; min-width: 0; }' +
      '.hp-dot { width: 8px; height: 8px; border-radius: 99px; background: #ef4444; box-shadow: 0 0 8px rgba(239, 68, 68, 0.75); flex-shrink: 0; }' +
      '.hp-title { font-size: 13px; font-weight: 800; color: #f3f4f6; letter-spacing: 0.03em; white-space: nowrap; }' +
      '.hp-hdr-actions { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }' +
      '.hp-icon-btn {' +
      '  width: 30px; height: 28px; border-radius: 10px; border: 1px solid #2e3442;' +
      '  background: #1b1f27; color: #cbd5e1; font-size: 12px; font-weight: 700;' +
      '  display: inline-flex; align-items: center; justify-content: center; padding: 0; cursor: pointer;' +
      '}' +
      '.hp-icon-btn:active { transform: scale(0.95); background: #262c38; }' +
      '.hp-selector-pill {' +
      '  display: flex; align-items: center; justify-content: space-between; gap: 8px;' +
      '  background: #0e1015; border: 1px solid #242936; border-radius: 11px;' +
      '  padding: 6px 10px; margin-bottom: 10px; min-height: 30px;' +
      '}' +
      '#__hud_picker_info {' +
      '  flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;' +
      '  font-size: 11px; color: #9ca3af; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;' +
      '}' +
      '#__hud_picker_dims {' +
      '  display: none; align-items: center; flex-shrink: 0;' +
      '  font-size: 10px; font-weight: 700; color: #2dd4bf;' +
      '  background: rgba(20, 184, 166, 0.12); border: 1px solid rgba(45, 212, 191, 0.35);' +
      '  border-radius: 7px; padding: 1px 6px; font-family: ui-monospace, monospace;' +
      '}' +
      '.hp-btn-grid {' +
      '  display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 6px; width: 100%;' +
      '}' +
      '.hp-btn {' +
      '  height: 36px; border-radius: 12px; border: 1px solid #2e3442;' +
      '  background: #1b1f27; color: #d4d8dc; font-size: 11px; font-weight: 700;' +
      '  display: flex; align-items: center; justify-content: center; padding: 0 4px;' +
      '  white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer;' +
      '  transition: transform 0.08s ease, filter 0.12s ease;' +
      '}' +
      '.hp-btn:active { transform: scale(0.96); }' +
      '#__hp_block {' +
      '  background: #dc2626; border: 1px solid #f87171; color: #ffffff; font-weight: 800;' +
      '  box-shadow: 0 2px 10px rgba(220, 38, 38, 0.35);' +
      '}' +
      '#__hp_block.has-target {' +
      '  background: #ef4444; border-color: #fca5a5;' +
      '  box-shadow: 0 3px 14px rgba(239, 68, 68, 0.55);' +
      '}' +
      '#__hp_user {' +
      '  background: #14b8a6; border: 1px solid #5eead4; color: #04201f; font-weight: 800;' +
      '  box-shadow: 0 2px 10px rgba(20, 184, 166, 0.30);' +
      '}' +
      '#__hp_user.editor-open {' +
      '  background: #2dd4bf; border-color: #99f6e4;' +
      '}' +
      '#__hp_inline_editor {' +
      '  display: none; margin-top: 10px; padding: 10px; border-radius: 14px;' +
      '  background: #0e1015; border: 1px solid #252b38;' +
      '  touch-action: auto; user-select: text; -webkit-user-select: text;' +
      '}' +
      '.hp-ed-hdr { display: flex; align-items: center; justify-content: space-between; margin-bottom: 7px; }' +
      '.hp-ed-title { font-size: 10px; font-weight: 800; color: #2dd4bf; letter-spacing: 0.07em; }' +
      '.hp-chip-row { display: flex; flex-wrap: wrap; gap: 5px; margin-bottom: 8px; }' +
      '.hp-chip {' +
      '  height: 24px; padding: 0 8px; border-radius: 8px; border: 1px solid #2a3140;' +
      '  background: #181c24; color: #9ca3af; font-size: 10px; font-weight: 700;' +
      '  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;' +
      '  display: inline-flex; align-items: center; cursor: pointer;' +
      '}' +
      '.hp-chip:active { border-color: #2dd4bf; color: #2dd4bf; }' +
      '.hp-ed-row { display: flex; gap: 6px; align-items: center; }' +
      '#__hp_inline_url_input {' +
      '  flex: 1; min-width: 0; height: 36px; padding: 0 10px; border-radius: 10px;' +
      '  border: 1px solid #14b8a6; background: #161920; color: #f3f4f6;' +
      '  font-size: 12px; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;' +
      '  outline: none; user-select: text; -webkit-user-select: text; touch-action: auto;' +
      '}' +
      '#__hp_inline_url_input:focus { border-color: #5eead4; box-shadow: 0 0 0 2px rgba(20, 184, 166, 0.22); }' +
      '#__hp_inline_confirm {' +
      '  height: 36px; padding: 0 14px; border-radius: 10px; border: 1px solid #5eead4;' +
      '  background: #14b8a6; color: #04201f; font-size: 11.5px; font-weight: 800;' +
      '  white-space: nowrap; cursor: pointer;' +
      '}' +
      '#__hp_inline_cancel {' +
      '  width: 34px; height: 36px; border-radius: 10px; border: 1px solid #2e3442;' +
      '  background: #1b1f27; color: #9ca3af; font-size: 13px; font-weight: 700;' +
      '  display: inline-flex; align-items: center; justify-content: center; padding: 0; cursor: pointer;' +
      '}';

    const panel = document.createElement('div');
    panel.className = 'hp-panel';
    panel.innerHTML =
      '<div id="__hp_drag_handle" class="hp-handle-wrap"><div class="hp-handle-pill"></div></div>' +
      '<div class="hp-header">' +
        '<div class="hp-title-wrap">' +
          '<span class="hp-dot"></span>' +
          '<span class="hp-title">Element Blocker</span>' +
        '</div>' +
        '<div class="hp-hdr-actions">' +
          '<button id="__hp_dock_toggle" class="hp-icon-btn" type="button" title="Move Top / Bottom">↕</button>' +
          '<button id="__hp_done" class="hp-icon-btn" type="button" title="Close">✕</button>' +
        '</div>' +
      '</div>' +
      '<div class="hp-selector-pill">' +
        '<span id="__hud_picker_info">Tap any element on page to select</span>' +
        '<span id="__hud_picker_dims"></span>' +
      '</div>' +
      '<div id="__hp_btn_grid" class="hp-btn-grid">' +
        '<button id="__hp_parent" class="hp-btn" type="button">↑ Broader</button>' +
        '<button id="__hp_child" class="hp-btn" type="button">↓ Narrow</button>' +
        '<button id="__hp_block" class="hp-btn" type="button">Block</button>' +
        '<button id="__hp_user" class="hp-btn" type="button">+ User</button>' +
        '<button id="__hp_undo" class="hp-btn" type="button">↩ Undo</button>' +
      '</div>' +
      '<div id="__hp_inline_editor">' +
        '<div class="hp-ed-hdr">' +
          '<span class="hp-ed-title">USER FILTER RULE</span>' +
        '</div>' +
        '<div class="hp-chip-row">' +
          '<button id="__hp_chip_domain" class="hp-chip" type="button">||domain^</button>' +
          '<button id="__hp_chip_path" class="hp-chip" type="button">||path/*</button>' +
          '<button id="__hp_chip_css" class="hp-chip" type="button">##selector</button>' +
          '<button id="__hp_chip_allow" class="hp-chip" type="button">@@allow</button>' +
        '</div>' +
        '<div class="hp-ed-row">' +
          '<input id="__hp_inline_url_input" type="text" autocomplete="off" autocorrect="off" autocapitalize="off" spellcheck="false" placeholder="Enter URL or filter rule..." />' +
          '<button id="__hp_inline_confirm" type="button">Add</button>' +
          '<button id="__hp_inline_cancel" type="button">✕</button>' +
        '</div>' +
      '</div>';

    mountRoot.appendChild(shadowStyle);
    mountRoot.appendChild(panel);
    document.documentElement.appendChild(pickerBar);

    (function setupPickerBarDrag(hostEl, dragSurface) {
      let dragging = false;
      let startClientX = 0;
      let startClientY = 0;
      let startLeft = 10;
      let startTop = 10;

      function clampBarPosition(nextLeft, nextTop) {
        const rect = hostEl.getBoundingClientRect();
        const vw = Math.max(240, window.innerWidth || document.documentElement.clientWidth || 360);
        const vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);
        const maxLeft = Math.max(4, vw - rect.width - 4);
        const maxTop = Math.max(4, vh - rect.height - 4);
        const clampedLeft = Math.min(maxLeft, Math.max(4, nextLeft));
        const clampedTop = Math.min(maxTop, Math.max(4, nextTop));
        hostEl.style.setProperty('left', clampedLeft + 'px', 'important');
        hostEl.style.setProperty('top', clampedTop + 'px', 'important');
        hostEl.style.setProperty('right', 'auto', 'important');
        hostEl.style.setProperty('bottom', 'auto', 'important');
      }

      function beginDrag(clientX, clientY, target) {
        if (target && target.closest && target.closest('button, input, textarea, #__hp_inline_editor')) return false;
        const rect = hostEl.getBoundingClientRect();
        dragging = true;
        startClientX = clientX;
        startClientY = clientY;
        startLeft = rect.left;
        startTop = rect.top;
        dragSurface.style.cursor = 'grabbing';
        return true;
      }

      function moveDrag(clientX, clientY) {
        if (!dragging) return;
        clampBarPosition(startLeft + (clientX - startClientX), startTop + (clientY - startClientY));
      }

      function endDrag() {
        if (!dragging) return;
        dragging = false;
        dragSurface.style.cursor = 'grab';
      }

      dragSurface.addEventListener('touchstart', function(ev) {
        if (!ev.touches || ev.touches.length !== 1) return;
        const t = ev.touches[0];
        if (beginDrag(t.clientX, t.clientY, ev.target)) {
          ev.stopPropagation();
        }
      }, { capture: true, passive: true });

      dragSurface.addEventListener('touchmove', function(ev) {
        if (!dragging || !ev.touches || ev.touches.length !== 1) return;
        ev.preventDefault();
        ev.stopPropagation();
        const t = ev.touches[0];
        moveDrag(t.clientX, t.clientY);
      }, { capture: true, passive: false });

      dragSurface.addEventListener('touchend', function(ev) {
        if (!dragging) return;
        ev.stopPropagation();
        endDrag();
      }, { capture: true, passive: true });

      dragSurface.addEventListener('touchcancel', endDrag, { capture: true, passive: true });

      dragSurface.addEventListener('mousedown', function(ev) {
        if (ev.button !== 0) return;
        if (beginDrag(ev.clientX, ev.clientY, ev.target)) {
          ev.preventDefault();
          ev.stopPropagation();
        }
      }, true);

      const onWinMouseMove = function(ev) {
        if (!dragging) return;
        moveDrag(ev.clientX, ev.clientY);
      };
      window.addEventListener('mousemove', onWinMouseMove, true);
      window.addEventListener('mouseup', endDrag, true);
      hostEl.__hudCleanupDrag = function() {
        window.removeEventListener('mousemove', onWinMouseMove, true);
        window.removeEventListener('mouseup', endDrag, true);
      };

      const dockBtn = pickerEl('__hp_dock_toggle');
      if (dockBtn) {
        dockBtn.addEventListener('click', function(ev) {
          ev.preventDefault();
          ev.stopPropagation();
          const rect = hostEl.getBoundingClientRect();
          const vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);
          const isUpperHalf = (rect.top + rect.height / 2) < (vh / 2);
          const targetTop = isUpperHalf ? (vh - rect.height - 14) : 10;
          clampBarPosition(rect.left, targetTop);
        }, true);
      }
    })(pickerBar, panel);

    pickerEl('__hp_parent').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (pickedEl && pickedEl.parentElement && pickedEl.parentElement !== document.body && pickedEl.parentElement !== document.documentElement) {
        pickerHistoryStack.push(pickedEl);
        pickedEl = pickedEl.parentElement;
        updatePickerHighlight();
      }
    }, true);

    pickerEl('__hp_child').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (pickerHistoryStack.length > 0) {
        pickedEl = pickerHistoryStack.pop();
        updatePickerHighlight();
      }
    }, true);

    pickerEl('__hp_block').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (!pickedEl) return;
      const targetEl = pickedEl;
      const sel = buildCssSelector(targetEl);
      if (!sel) return;
      if (targetEl.tagName === 'IFRAME') {
        try {
          targetEl.setAttribute('data-hud-blocked-embed', '1');
          if (targetEl.hasAttribute('srcdoc')) targetEl.removeAttribute('srcdoc');
        } catch (e) {}
      }
      if (window.HudBridge && typeof window.HudBridge.addBlockedSelector === 'function') {
        try {
          const updated = JSON.parse(window.HudBridge.addBlockedSelector(host, sel));
          applyBlockedSelectors(updated);
        } catch (err) {}
      }
      pickedEl = null;
      pickerHistoryStack = [];
      updatePickerHighlight();
    }, true);

    let pendingUserTargetEl = null;
    let pendingUserSelector = '';
    let pendingUserLinkUrl = '';

    function closeInlineUserField() {
      pendingUserTargetEl = null;
      pendingUserSelector = '';
      pendingUserLinkUrl = '';
      const box = pickerEl('__hp_inline_editor');
      if (box) box.style.display = 'none';
      const uBtn = pickerEl('__hp_user');
      if (uBtn) uBtn.classList.remove('editor-open');
    }

    function openInlineUserFieldInPicker(targetEl, sel) {
      pendingUserTargetEl = targetEl || null;
      pendingUserSelector = sel || '';
      pendingUserLinkUrl = targetEl ? extractElementLinkUrl(targetEl) : '';
      const defaultValue = pendingUserLinkUrl
        ? ('||' + pendingUserLinkUrl.replace(/^https?:\/\//i, '') + '^')
        : (sel ? (host ? (host + '##' + sel) : sel) : (host ? ('||' + host + '^') : ''));
      const box = pickerEl('__hp_inline_editor');
      const inp = pickerEl('__hp_inline_url_input');
      const uBtn = pickerEl('__hp_user');
      if (box && inp) {
        box.style.display = 'block';
        if (uBtn) uBtn.classList.add('editor-open');
        inp.value = defaultValue || '';
        setTimeout(function() {
          try {
            inp.focus();
            inp.setSelectionRange(inp.value.length, inp.value.length);
          } catch (e) {}
        }, 30);
      }
    }

    function setInlineRuleValue(val) {
      const inp = pickerEl('__hp_inline_url_input');
      if (!inp) return;
      inp.value = val;
      try {
        inp.focus();
        inp.setSelectionRange(val.length, val.length);
      } catch (e) {}
    }

    pickerEl('__hp_chip_domain').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      let h = host || '';
      if (pendingUserLinkUrl) {
        try { h = new URL(pendingUserLinkUrl).hostname.replace(/^www\./i, ''); } catch (e) {}
      }
      setInlineRuleValue(h ? ('||' + h + '^') : '||example.com^');
    }, true);

    pickerEl('__hp_chip_path').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (pendingUserLinkUrl) {
        try {
          const u = new URL(pendingUserLinkUrl);
          setInlineRuleValue('||' + u.hostname + u.pathname + '*');
          return;
        } catch (e) {}
      }
      setInlineRuleValue(host ? ('||' + host + '/path/*') : '||example.com/path/*');
    }, true);

    pickerEl('__hp_chip_css').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      const s = pendingUserSelector || (pickedEl ? buildCssSelector(pickedEl) : '.ad-class');
      setInlineRuleValue(host ? (host + '##' + s) : ('##' + s));
    }, true);

    pickerEl('__hp_chip_allow').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      const inp = pickerEl('__hp_inline_url_input');
      const cur = (inp && inp.value ? inp.value : '').trim();
      if (cur.startsWith('@@')) {
        setInlineRuleValue(cur.slice(2));
      } else if (cur) {
        setInlineRuleValue('@@' + cur);
      } else {
        setInlineRuleValue(host ? ('@@||' + host + '^') : '@@||example.com^');
      }
    }, true);

    pickerEl('__hp_user').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      const box = pickerEl('__hp_inline_editor');
      if (box && box.style.display === 'block' && !pickedEl) {
        closeInlineUserField();
        return;
      }
      const targetEl = pickedEl;
      const sel = targetEl ? buildCssSelector(targetEl) : '';
      openInlineUserFieldInPicker(targetEl, sel);
    }, true);

    pickerEl('__hp_inline_confirm').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      const inp = pickerEl('__hp_inline_url_input');
      const finalRule = (inp && inp.value ? inp.value : '').trim();
      const sel = pendingUserSelector;
      if (!finalRule) return;
      if (window.HudBridge && typeof window.HudBridge.addUserFilterRuleFromPicker === 'function') {
        try {
          window.HudBridge.addUserFilterRuleFromPicker(finalRule, host, sel);
        } catch (err) {}
      }
      const info = pickerEl('__hud_picker_info');
      if (info) {
        const shortRule = finalRule.length > 38 ? (finalRule.slice(0, 38) + '…') : finalRule;
        info.textContent = '+User: ' + shortRule;
      }
      closeInlineUserField();
      pickedEl = null;
      pickerHistoryStack = [];
      updatePickerHighlight();
    }, true);

    pickerEl('__hp_inline_cancel').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      closeInlineUserField();
    }, true);

    pickerEl('__hp_undo').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (window.HudBridge && typeof window.HudBridge.undoBlockedSelector === 'function') {
        try {
          const updated = JSON.parse(window.HudBridge.undoBlockedSelector(host));
          applyBlockedSelectors(updated);
        } catch (err) {}
      }
    }, true);

    pickerEl('__hp_done').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      window.__hudStopPicker();
    }, true);

    document.addEventListener('touchstart', onPickerDocTouchStart, { capture: true, passive: true });
    document.addEventListener('touchmove', onPickerDocTouchMove, { capture: true, passive: true });
    document.addEventListener('touchend', onPickerDocTouchEnd, { capture: true, passive: false });
    document.addEventListener('pointerdown', onPickerDocSuppress, true);
    document.addEventListener('pointerup', onPickerDocSuppress, true);
    document.addEventListener('mousedown', onPickerDocSuppress, true);
    document.addEventListener('mouseup', onPickerDocSuppress, true);
    document.addEventListener('click', onPickerDocClick, true);
    window.addEventListener('scroll', onPickerScroll, { capture: true, passive: true });
  };

  // ---------------------------------------------------------------------------
  // 8a. INTERACTIVE ELEMENT DARKEN PICKER (REDESIGNED SHADOW-DOM HUD)
  // ---------------------------------------------------------------------------
  let darkPickerActive = false;
  let darkPickedEl = null;
  let darkHighlightedEl = null;
  let darkPickerHistoryStack = [];
  let darkPickerBar = null;
  let darkPickerShadow = null;
  let darkPickerCss = null;
  let darkPickerTouchX = 0;
  let darkPickerTouchY = 0;
  let darkPickerTouchMoved = false;
  let darkPickerLastTouchTs = 0;
  let selectedDarkModeKey = 'bg_text';

  const DARK_PICKER_MODES = [
    { key: 'bg_text', label: 'Dark background + light text' },
    { key: 'bg_only', label: 'Dark background only' },
    { key: 'text_only', label: 'Light text only' },
    { key: 'dim_media', label: 'Dim media / soft filter' },
    { key: 'strip_bg', label: 'Strip light background / gradient' },
    { key: 'invert_soft', label: 'Smart soft inversion' }
  ];

  function darkPickerEl(id) {
    if (darkPickerShadow) return darkPickerShadow.getElementById(id);
    return document.getElementById(id);
  }

  function clearDarkPickedOutline() {
    if (darkHighlightedEl) {
      try { darkHighlightedEl.removeAttribute('data-hud-dark-picked'); } catch (e) {}
      darkHighlightedEl = null;
    }
    try {
      document.querySelectorAll('[data-hud-dark-picked="1"]').forEach(function(el) {
        el.removeAttribute('data-hud-dark-picked');
      });
    } catch (e) {}
  }

  function updateDarkPickerHighlight() {
    clearDarkPickedOutline();
    const applyBtn = darkPickerEl('__hdp_apply');
    const infoEl = darkPickerEl('__hud_dark_picker_info');
    const dimsEl = darkPickerEl('__hud_dark_picker_dims');

    if (applyBtn) {
      applyBtn.classList.toggle('has-target', Boolean(darkPickedEl && darkPickedEl.isConnected));
    }
    if (!darkPickedEl || !darkPickedEl.isConnected) {
      if (infoEl) infoEl.textContent = 'Tap any element on page to darken';
      if (dimsEl) {
        dimsEl.textContent = '';
        dimsEl.style.display = 'none';
      }
      return;
    }
    darkPickedEl.setAttribute('data-hud-dark-picked', '1');
    darkHighlightedEl = darkPickedEl;
    const r = darkPickedEl.getBoundingClientRect();
    if (infoEl) {
      const sel = buildCssSelector(darkPickedEl);
      infoEl.textContent = sel.length > 44 ? (sel.slice(0, 44) + '…') : sel;
    }
    if (dimsEl) {
      dimsEl.textContent = Math.round(r.width) + '×' + Math.round(r.height);
      dimsEl.style.display = 'inline-flex';
    }
  }

  function pickDarkElementAt(clientX, clientY) {
    if (!darkPickerActive) return;
    darkPickerHistoryStack = [];
    let hit = null;
    try {
      hit = document.elementFromPoint(clientX, clientY);
    } catch (e) {}
    if (hit && !isHudOwnEl(hit) && hit !== document.body && hit !== document.documentElement) {
      darkPickedEl = hit;
      updateDarkPickerHighlight();
    }
  }

  function isDarkPickerBarTarget(target) {
    if (!target) return false;
    if (darkPickerBar && (target === darkPickerBar || darkPickerBar.contains(target))) return true;
    if (darkPickerShadow && target.getRootNode && target.getRootNode() === darkPickerShadow) return true;
    return false;
  }

  function onDarkPickerTouchStart(e) {
    if (!darkPickerActive || isDarkPickerBarTarget(e.target)) return;
    if (e.touches && e.touches.length === 1) {
      darkPickerTouchX = e.touches[0].clientX;
      darkPickerTouchY = e.touches[0].clientY;
      darkPickerTouchMoved = false;
    }
  }

  function onDarkPickerTouchMove(e) {
    if (!darkPickerActive || !e.touches || e.touches.length !== 1) return;
    if (Math.abs(e.touches[0].clientX - darkPickerTouchX) > 12 || Math.abs(e.touches[0].clientY - darkPickerTouchY) > 12) {
      darkPickerTouchMoved = true;
    }
  }

  function onDarkPickerTouchEnd(e) {
    if (!darkPickerActive || isDarkPickerBarTarget(e.target)) return;
    if (darkPickerTouchMoved) return;
    if (e.changedTouches && e.changedTouches.length > 0) {
      e.preventDefault();
      e.stopPropagation();
      e.stopImmediatePropagation();
      darkPickerLastTouchTs = Date.now();
      pickDarkElementAt(e.changedTouches[0].clientX, e.changedTouches[0].clientY);
    }
  }

  function onDarkPickerSuppress(e) {
    if (!darkPickerActive || isDarkPickerBarTarget(e.target)) return;
    e.preventDefault();
    e.stopPropagation();
    e.stopImmediatePropagation();
  }

  function onDarkPickerClick(e) {
    if (!darkPickerActive || isDarkPickerBarTarget(e.target)) return;
    e.preventDefault();
    e.stopPropagation();
    e.stopImmediatePropagation();
    if (Date.now() - darkPickerLastTouchTs < 600) return;
    pickDarkElementAt(e.clientX, e.clientY);
  }

  function onDarkPickerScroll() {
    if (darkPickerActive && darkPickedEl) updateDarkPickerHighlight();
  }

  window.__hudStopDarkPicker = function() {
    darkPickerActive = false;
    darkPickedEl = null;
    darkPickerHistoryStack = [];
    clearDarkPickedOutline();
    document.removeEventListener('touchstart', onDarkPickerTouchStart, true);
    document.removeEventListener('touchmove', onDarkPickerTouchMove, true);
    document.removeEventListener('touchend', onDarkPickerTouchEnd, true);
    document.removeEventListener('pointerdown', onDarkPickerSuppress, true);
    document.removeEventListener('pointerup', onDarkPickerSuppress, true);
    document.removeEventListener('mousedown', onDarkPickerSuppress, true);
    document.removeEventListener('mouseup', onDarkPickerSuppress, true);
    document.removeEventListener('click', onDarkPickerClick, true);
    window.removeEventListener('scroll', onDarkPickerScroll, true);
    if (darkPickerBar && typeof darkPickerBar.__hudCleanupDrag === 'function') {
      try { darkPickerBar.__hudCleanupDrag(); } catch (e) {}
    }
    if (darkPickerCss) { darkPickerCss.remove(); darkPickerCss = null; }
    if (darkPickerBar) { darkPickerBar.remove(); darkPickerBar = null; }
    darkPickerShadow = null;
    try {
      if (window.HudBridge && typeof window.HudBridge.onDarkPickerClosed === 'function') {
        window.HudBridge.onDarkPickerClosed(host);
      }
    } catch (e) {}
  };

  window.__hudStartDarkPicker = function() {
    if (isInternal) return;
    if (pickerActive && typeof window.__hudStopPicker === 'function') {
      window.__hudStopPicker();
    }
    if (darkPickerActive) { window.__hudStopDarkPicker(); return; }
    darkPickerActive = true;
    darkPickedEl = null;
    darkPickerHistoryStack = [];

    darkPickerCss = document.createElement('style');
    darkPickerCss.id = '__hud_dark_picker_css';
    darkPickerCss.textContent =
      '[data-hud-dark-picked="1"] {' +
      ' outline: 2.5px solid #34d399 !important;' +
      ' outline-offset: -2.5px !important;' +
      ' box-shadow: inset 0 0 0 2.5px #34d399, inset 0 0 0 9999px rgba(52, 211, 153, 0.10) !important;' +
      '}\n' +
      '#__hud_dark_picker_bar {' +
      ' all: initial !important;' +
      ' position: fixed !important;' +
      ' top: 10px !important;' +
      ' left: 10px !important;' +
      ' width: calc(100vw - 20px) !important;' +
      ' max-width: 520px !important;' +
      ' z-index: 2147483647 !important;' +
      ' display: block !important;' +
      ' background: transparent !important;' +
      ' border: none !important;' +
      ' margin: 0 !important;' +
      ' padding: 0 !important;' +
      ' pointer-events: auto !important;' +
      '}';
    (document.head || document.documentElement).appendChild(darkPickerCss);

    let modeOptionsHtml = '';
    for (let i = 0; i < DARK_PICKER_MODES.length; i++) {
      const m = DARK_PICKER_MODES[i];
      const selAttr = m.key === selectedDarkModeKey ? ' selected' : '';
      modeOptionsHtml += '<option value="' + m.key + '"' + selAttr + '>' + m.label + '</option>';
    }

    darkPickerBar = document.createElement('div');
    darkPickerBar.id = '__hud_dark_picker_bar';

    let mountRoot = null;
    try {
      darkPickerShadow = darkPickerBar.attachShadow({ mode: 'open' });
      mountRoot = darkPickerShadow;
    } catch (e) {
      darkPickerShadow = null;
      mountRoot = darkPickerBar;
    }

    const shadowStyle = document.createElement('style');
    shadowStyle.textContent =
      '*, *::before, *::after { box-sizing: border-box; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }' +
      '.hdp-panel {' +
      '  background: rgba(20, 23, 29, 0.97);' +
      '  border: 1px solid #2c3240;' +
      '  border-radius: 20px;' +
      '  padding: 6px 12px 12px 12px;' +
      '  color: #e5e7eb;' +
      '  box-shadow: 0 16px 38px rgba(0, 0, 0, 0.72), 0 0 0 1px rgba(255, 255, 255, 0.03) inset;' +
      '  cursor: grab; user-select: none; -webkit-user-select: none;' +
      '}' +
      '.hdp-handle-wrap { display: flex; justify-content: center; padding: 2px 0 8px 0; cursor: grab; }' +
      '.hdp-handle-pill { width: 38px; height: 4px; border-radius: 99px; background: #363e4d; }' +
      '.hdp-header { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 8px; }' +
      '.hdp-title-wrap { display: flex; align-items: center; gap: 7px; min-width: 0; }' +
      '.hdp-dot { width: 8px; height: 8px; border-radius: 99px; background: #34d399; box-shadow: 0 0 8px rgba(52, 211, 153, 0.75); flex-shrink: 0; }' +
      '.hdp-title { font-size: 13px; font-weight: 800; color: #f3f4f6; letter-spacing: 0.03em; white-space: nowrap; }' +
      '.hdp-hdr-actions { display: flex; align-items: center; gap: 6px; flex-shrink: 0; }' +
      '.hdp-icon-btn {' +
      '  width: 30px; height: 28px; border-radius: 10px; border: 1px solid #2e3442;' +
      '  background: #1b1f27; color: #cbd5e1; font-size: 12px; font-weight: 700;' +
      '  display: inline-flex; align-items: center; justify-content: center; padding: 0; cursor: pointer;' +
      '}' +
      '.hdp-selector-pill {' +
      '  display: flex; align-items: center; justify-content: space-between; gap: 8px;' +
      '  background: #0e1015; border: 1px solid #242936; border-radius: 11px;' +
      '  padding: 6px 10px; margin-bottom: 8px; min-height: 30px;' +
      '}' +
      '#__hud_dark_picker_info {' +
      '  flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;' +
      '  font-size: 11px; color: #9ca3af; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;' +
      '}' +
      '#__hud_dark_picker_dims {' +
      '  display: none; align-items: center; flex-shrink: 0;' +
      '  font-size: 10px; font-weight: 700; color: #34d399;' +
      '  background: rgba(52, 211, 153, 0.12); border: 1px solid rgba(52, 211, 153, 0.35);' +
      '  border-radius: 7px; padding: 1px 6px; font-family: ui-monospace, monospace;' +
      '}' +
      '.hdp-mode-row { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; }' +
      '.hdp-mode-lbl { font-size: 11px; font-weight: 700; color: #9ca3af; white-space: nowrap; }' +
      '#__hdp_mode_select {' +
      '  flex: 1; min-width: 0; height: 34px; padding: 0 10px; border-radius: 10px;' +
      '  border: 1px solid #2e3442; background: #161920; color: #f3f4f6;' +
      '  font-size: 11.5px; font-weight: 700; outline: none;' +
      '}' +
      '.hdp-btn-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 6px; width: 100%; }' +
      '.hdp-btn {' +
      '  height: 36px; border-radius: 12px; border: 1px solid #2e3442;' +
      '  background: #1b1f27; color: #d4d8dc; font-size: 11px; font-weight: 700;' +
      '  display: flex; align-items: center; justify-content: center; padding: 0 4px;' +
      '  white-space: nowrap; overflow: hidden; text-overflow: ellipsis; cursor: pointer;' +
      '}' +
      '#__hdp_apply {' +
      '  background: #10b981; border: 1px solid #6ee7b7; color: #042016; font-weight: 800;' +
      '  box-shadow: 0 2px 10px rgba(16, 185, 129, 0.30);' +
      '}' +
      '#__hdp_apply.has-target {' +
      '  background: #34d399; border-color: #a7f3d0;' +
      '  box-shadow: 0 3px 14px rgba(52, 211, 153, 0.50);' +
      '}';

    const panel = document.createElement('div');
    panel.className = 'hdp-panel';
    panel.innerHTML =
      '<div id="__hdp_drag_handle" class="hdp-handle-wrap"><div class="hdp-handle-pill"></div></div>' +
      '<div class="hdp-header">' +
        '<div class="hdp-title-wrap">' +
          '<span class="hdp-dot"></span>' +
          '<span class="hdp-title">Darken Picker</span>' +
        '</div>' +
        '<div class="hdp-hdr-actions">' +
          '<button id="__hdp_dock_toggle" class="hdp-icon-btn" type="button" title="Move Top / Bottom">↕</button>' +
          '<button id="__hdp_done" class="hdp-icon-btn" type="button" title="Close">✕</button>' +
        '</div>' +
      '</div>' +
      '<div class="hdp-selector-pill">' +
        '<span id="__hud_dark_picker_info">Tap any element on page to darken</span>' +
        '<span id="__hud_dark_picker_dims"></span>' +
      '</div>' +
      '<div class="hdp-mode-row">' +
        '<span class="hdp-mode-lbl">Mode</span>' +
        '<select id="__hdp_mode_select">' + modeOptionsHtml + '</select>' +
      '</div>' +
      '<div id="__hdp_btn_grid" class="hdp-btn-grid">' +
        '<button id="__hdp_parent" class="hdp-btn" type="button">↑ Broader</button>' +
        '<button id="__hdp_child" class="hdp-btn" type="button">↓ Narrow</button>' +
        '<button id="__hdp_apply" class="hdp-btn" type="button">Darken</button>' +
        '<button id="__hdp_undo" class="hdp-btn" type="button">↩ Undo</button>' +
      '</div>';

    mountRoot.appendChild(shadowStyle);
    mountRoot.appendChild(panel);
    document.documentElement.appendChild(darkPickerBar);

    (function setupDarkPickerBarDrag(hostEl, dragSurface) {
      let dragging = false;
      let startClientX = 0;
      let startClientY = 0;
      let startLeft = 10;
      let startTop = 10;

      function clampPos(nextLeft, nextTop) {
        const rect = hostEl.getBoundingClientRect();
        const vw = Math.max(240, window.innerWidth || document.documentElement.clientWidth || 360);
        const vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);
        const maxLeft = Math.max(4, vw - rect.width - 4);
        const maxTop = Math.max(4, vh - rect.height - 4);
        hostEl.style.setProperty('left', Math.min(maxLeft, Math.max(4, nextLeft)) + 'px', 'important');
        hostEl.style.setProperty('top', Math.min(maxTop, Math.max(4, nextTop)) + 'px', 'important');
        hostEl.style.setProperty('right', 'auto', 'important');
        hostEl.style.setProperty('bottom', 'auto', 'important');
      }

      function startDarkDrag(cx, cy, target) {
        if (target && target.closest && target.closest('button, select, option')) return false;
        const rect = hostEl.getBoundingClientRect();
        dragging = true;
        startClientX = cx;
        startClientY = cy;
        startLeft = rect.left;
        startTop = rect.top;
        dragSurface.style.cursor = 'grabbing';
        return true;
      }

      function moveDrag(cx, cy) {
        if (!dragging) return;
        clampPos(startLeft + (cx - startClientX), startTop + (cy - startClientY));
      }

      function endDrag() {
        if (!dragging) return;
        dragging = false;
        dragSurface.style.cursor = 'grab';
      }

      dragSurface.addEventListener('touchstart', function(ev) {
        if (!ev.touches || ev.touches.length !== 1) return;
        const t = ev.touches[0];
        if (startDarkDrag(t.clientX, t.clientY, ev.target)) ev.stopPropagation();
      }, { capture: true, passive: true });

      dragSurface.addEventListener('touchmove', function(ev) {
        if (!dragging || !ev.touches || ev.touches.length !== 1) return;
        ev.preventDefault();
        ev.stopPropagation();
        const t = ev.touches[0];
        moveDrag(t.clientX, t.clientY);
      }, { capture: true, passive: false });

      dragSurface.addEventListener('touchend', function(ev) {
        if (!dragging) return;
        ev.stopPropagation();
        endDrag();
      }, { capture: true, passive: true });

      dragSurface.addEventListener('touchcancel', endDrag, { capture: true, passive: true });

      dragSurface.addEventListener('mousedown', function(ev) {
        if (ev.button !== 0) return;
        if (startDarkDrag(ev.clientX, ev.clientY, ev.target)) {
          ev.preventDefault();
          ev.stopPropagation();
        }
      }, true);

      const onWinMove = function(ev) { if (dragging) moveDrag(ev.clientX, ev.clientY); };
      window.addEventListener('mousemove', onWinMove, true);
      window.addEventListener('mouseup', endDrag, true);
      hostEl.__hudCleanupDrag = function() {
        window.removeEventListener('mousemove', onWinMove, true);
        window.removeEventListener('mouseup', endDrag, true);
      };

      const dockBtn = darkPickerEl('__hdp_dock_toggle');
      if (dockBtn) {
        dockBtn.addEventListener('click', function(ev) {
          ev.preventDefault();
          ev.stopPropagation();
          const rect = hostEl.getBoundingClientRect();
          const vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);
          const isUpper = (rect.top + rect.height / 2) < (vh / 2);
          clampPos(rect.left, isUpper ? (vh - rect.height - 14) : 10);
        }, true);
      }
    })(darkPickerBar, panel);

    const modeSelect = darkPickerEl('__hdp_mode_select');
    if (modeSelect) {
      modeSelect.addEventListener('change', function() {
        selectedDarkModeKey = modeSelect.value || 'bg_text';
      });
    }

    darkPickerEl('__hdp_parent').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (darkPickedEl && darkPickedEl.parentElement && darkPickedEl.parentElement !== document.body && darkPickedEl.parentElement !== document.documentElement) {
        darkPickerHistoryStack.push(darkPickedEl);
        darkPickedEl = darkPickedEl.parentElement;
        updateDarkPickerHighlight();
      }
    }, true);

    darkPickerEl('__hdp_child').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (darkPickerHistoryStack.length > 0) {
        darkPickedEl = darkPickerHistoryStack.pop();
        updateDarkPickerHighlight();
      }
    }, true);

    darkPickerEl('__hdp_apply').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (!darkPickedEl) return;
      const sel = buildCssSelector(darkPickedEl);
      if (!sel) return;
      const modeVal = (darkPickerEl('__hdp_mode_select') && darkPickerEl('__hdp_mode_select').value) || selectedDarkModeKey || 'bg_text';
      darkPickedEl = null;
      darkPickerHistoryStack = [];
      clearDarkPickedOutline();
      const infoEl = darkPickerEl('__hud_dark_picker_info');
      if (infoEl) infoEl.textContent = 'Applied: ' + (sel.length > 34 ? sel.slice(0, 34) + '…' : sel);
      if (window.HudBridge && typeof window.HudBridge.addDarkRule === 'function') {
        try {
          const updated = JSON.parse(window.HudBridge.addDarkRule(host, sel, modeVal));
          applyDarkRules(updated);
        } catch (err) {}
      }
    }, true);

    darkPickerEl('__hdp_undo').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (window.HudBridge && typeof window.HudBridge.undoDarkRule === 'function') {
        try {
          const updated = JSON.parse(window.HudBridge.undoDarkRule(host));
          applyDarkRules(updated);
        } catch (err) {}
      }
    }, true);

    darkPickerEl('__hdp_done').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      window.__hudStopDarkPicker();
    }, true);

    document.addEventListener('touchstart', onDarkPickerTouchStart, { capture: true, passive: true });
    document.addEventListener('touchmove', onDarkPickerTouchMove, { capture: true, passive: true });
    document.addEventListener('touchend', onDarkPickerTouchEnd, { capture: true, passive: false });
    document.addEventListener('pointerdown', onDarkPickerSuppress, true);
    document.addEventListener('pointerup', onDarkPickerSuppress, true);
    document.addEventListener('mousedown', onDarkPickerSuppress, true);
    document.addEventListener('mouseup', onDarkPickerSuppress, true);
    document.addEventListener('click', onDarkPickerClick, true);
    window.addEventListener('scroll', onDarkPickerScroll, { capture: true, passive: true });
  };

  // ---------------------------------------------------------------------------
  // 8b. CHROME IN-PLACE FULL-PAGE TRANSLATE (FLOATING INFOBAR + VIEWPORT-FIRST
  //     DOM TREEWALKER + SHADOW DOM + MUTATION OBSERVER + INSTANT RESTORE)
  // ---------------------------------------------------------------------------
  const LANG_NAMES_MAP = {
    'hr': 'Hrvatski', 'en': 'English', 'de': 'Deutsch', 'it': 'Italiano',
    'fr': 'Français', 'es': 'Español', 'sl': 'Slovenščina', 'sr': 'Srpski',
    'bs': 'Bosanski', 'ru': 'Русский', 'uk': 'Українська', 'pl': 'Polski',
    'cs': 'Čeština', 'sk': 'Slovenčina', 'hu': 'Magyar', 'nl': 'Nederlands',
    'pt': 'Português', 'sv': 'Svenska', 'no': 'Norsk', 'da': 'Dansk',
    'fi': 'Suomi', 'el': 'Ελληνικά', 'tr': 'Türkçe', 'ar': 'العربية',
    'he': 'עברית', 'zh-CN': '中文 简体', 'zh-TW': '中文 繁體',
    'ja': '日本語', 'ko': '한국어', 'hi': 'हिन्दी', 'ro': 'Română',
    'bg': 'Български', 'sq': 'Shqip', 'mk': 'Македонски'
  };

  function normLang(code) {
    if (!code || typeof code !== 'string') return '';
    let c = code.trim().replace('_', '-');
    if (/^(zh-cn|zh-hans|zh)$/i.test(c)) return 'zh-CN';
    if (/^(zh-tw|zh-hant)$/i.test(c)) return 'zh-TW';
    const dash = c.indexOf('-');
    if (dash > 0) c = c.slice(0, dash);
    return c.toLowerCase();
  }

  function langDisplayName(code) {
    const n = normLang(code);
    if (!n || n === 'auto') return 'Detected';
    return LANG_NAMES_MAP[n] || n.toUpperCase();
  }

  function detectPageSourceLanguage() {
    try {
      const rawBodyText = (document.body ? (document.body.innerText || '') : '').slice(0, 1600);
      const lowSample = rawBodyText.toLowerCase();

      // 1. Non-Latin scripts first (Russian / Ukrainian / CJK / Arabic)
      const cyrMatches = rawBodyText.match(/[а-яёіїєґ]/gi);
      if (cyrMatches && cyrMatches.length >= 3) {
        if (/[іїєґ]/i.test(rawBodyText)) return 'uk';
        return 'ru';
      }
      if (/[一-鿿]{2,}/.test(rawBodyText)) return 'zh-CN';
      if (/[぀-ヿ]{2,}/.test(rawBodyText)) return 'ja';
      if (/[가-힯]{2,}/.test(rawBodyText)) return 'ko';
      if (/[؀-ۿ]{3,}/.test(rawBodyText)) return 'ar';

      // 2. Score Latin-script languages from visible text
      const scores = { en: 0, de: 0, it: 0, fr: 0, es: 0, hr: 0 };
      const enHit = lowSample.match(/\b(the|and|that|have|with|from|this|which|their|about|are|was|were|for|you|your)\b/g);
      if (enHit) scores.en = enHit.length;
      const deHit = lowSample.match(/\b(und|der|die|das|nicht|mit|auf|für|von|sind|ist|ein|eine)\b/g);
      if (deHit) scores.de = deHit.length;
      const itHit = lowSample.match(/\b(che|non|per|con|una|sono|della|questo|anche|del|alla)\b/g);
      if (itHit) scores.it = itHit.length;
      const frHit = lowSample.match(/\b(les|des|est|pour|dans|que|sur|pas|avec|une|qui|sont)\b/g);
      if (frHit) scores.fr = frHit.length;
      const esHit = lowSample.match(/\b(los|las|por|para|con|una|como|pero|más|este|del|que)\b/g);
      if (esHit) scores.es = esHit.length;
      const hrHit = lowSample.match(/\b(je|su|sam|smo|ste|koji|koja|koje|nije|nisu|ali|ili|za|od|do|na|kao|što|više)\b/g);
      if (hrHit) scores.hr = hrHit.length;

      let bestLang = '';
      let bestScore = 0;
      Object.keys(scores).forEach(function(k) {
        if (scores[k] > bestScore) {
          bestScore = scores[k];
          bestLang = k;
        }
      });
      if (bestScore >= 2 && bestLang) {
        return bestLang;
      }

      // 3. Fallback to HTML lang or locale metadata
      const htmlLang = normLang(document.documentElement ? document.documentElement.getAttribute('lang') : '');
      if (htmlLang && htmlLang !== 'und') return htmlLang;
      const ogLoc = document.querySelector('meta[property="og:locale"], meta[http-equiv="content-language"]');
      if (ogLoc) {
        const ml = normLang(ogLoc.getAttribute('content') || '');
        if (ml && ml !== 'und') return ml;
      }
      if (bestLang) return bestLang;
    } catch (e) {}
    return '';
  }

  const origTextNodeMap = new WeakMap();
  const origAttrMap = new WeakMap();
  const translatedNodesSet = new WeakSet();
  const translatedAttrNodesSet = new WeakSet();
  const clientTransCache = new Map(); // key: targetLang + '|' + origTrimmed -> translatedText

  let pageTranslateActive = false;
  let pageTranslateLoading = false;
  let activeTargetLang = normLang(cfg.targetLang || 'hr') || 'hr';
  let detectedSourceLang = '';
  let chromeTranslateBar = null;
  let chromeTranslateMenu = null;
  let translateObserver = null;
  let translateScrollTimer = null;
  let translateBatchSeq = 0;
  const pendingBatches = new Map();

  const TRANS_SKIP_TAGS = new Set([
    'SCRIPT', 'STYLE', 'NOSCRIPT', 'CODE', 'PRE', 'KBD', 'SAMP', 'VAR',
    'TEXTAREA', 'INPUT', 'SELECT', 'OPTION', 'SVG', 'MATH', 'CANVAS', 'IFRAME', 'OBJECT', 'EMBED'
  ]);

  function isNoTranslateEl(el) {
    if (!el || el.nodeType !== 1) return false;
    if (isHudOwnEl(el)) return true;
    if (el.getAttribute('translate') === 'no') return true;
    if (el.classList && el.classList.contains('notranslate')) return true;
    return Boolean(el.closest && el.closest('[translate="no"], .notranslate, [id^="__hud_"]'));
  }

  function collectTranslatableItems(viewportOnly) {
    const items = []; // { type: 'text'|'attr', node, attrName?, origText, trimmed, inViewport }
    const vh = (window.innerHeight || 820) + 180;

    function scanRoot(rootNode) {
      if (!rootNode) return;
      const walker = document.createTreeWalker(rootNode, NodeFilter.SHOW_TEXT, null, false);
      let tn;
      while ((tn = walker.nextNode())) {
        if (translatedNodesSet.has(tn)) continue;
        const parent = tn.parentElement;
        if (!parent || TRANS_SKIP_TAGS.has(parent.tagName) || isNoTranslateEl(parent)) continue;
        const raw = origTextNodeMap.has(tn) ? origTextNodeMap.get(tn) : tn.nodeValue;
        if (!raw) continue;
        const trimmed = raw.trim();
        if (trimmed.length < 2) continue;
        // Skip pure numbers, symbols, URLs, or single-letter tokens
        if (/^[\d\s.,:%$€£¥+\-–—/\|•·*()[\]{}!?@#&=_<>~^`'"«»„“]+$/.test(trimmed)) continue;
        if (/^https?:\/\/\S+$/i.test(trimmed)) continue;
        if (!origTextNodeMap.has(tn)) {
          origTextNodeMap.set(tn, raw);
        }
        let inVp = false;
        try {
          const r = parent.getBoundingClientRect();
          if (r.width > 0 && r.height > 0 && r.bottom >= -80 && r.top <= vh) {
            inVp = true;
          }
        } catch (e) {}
        if (viewportOnly && !inVp) continue;
        items.push({ type: 'text', node: tn, origText: raw, trimmed: trimmed, inViewport: inVp });
      }

      // Also scan inputs/buttons with placeholder, value, aria-label, or title
      if (rootNode.querySelectorAll) {
        const attrEls = rootNode.querySelectorAll('input[placeholder], textarea[placeholder], input[type="submit"][value], input[type="button"][value], [aria-label]');
        for (let i = 0; i < attrEls.length; i++) {
          const el = attrEls[i];
          if (translatedAttrNodesSet.has(el) || isNoTranslateEl(el)) continue;
          let inVp = false;
          try {
            const r = el.getBoundingClientRect();
            if (r.width > 0 && r.height > 0 && r.bottom >= -80 && r.top <= vh) inVp = true;
          } catch (e) {}
          if (viewportOnly && !inVp) continue;

          let saved = origAttrMap.get(el);
          if (!saved) {
            saved = {};
            origAttrMap.set(el, saved);
          }
          ['placeholder', 'value', 'aria-label'].forEach(function(attr) {
            if (attr === 'value' && el.tagName !== 'INPUT') return;
            if (attr === 'value' && el.type !== 'submit' && el.type !== 'button') return;
            const val = saved[attr] !== undefined ? saved[attr] : el.getAttribute(attr);
            if (!val) return;
            const tr = val.trim();
            if (tr.length < 2 || /^[\d\s.,:%$€£+\-/|•·]+$/.test(tr)) return;
            if (saved[attr] === undefined) saved[attr] = val;
            items.push({ type: 'attr', node: el, attrName: attr, origText: val, trimmed: tr, inViewport: inVp });
          });
        }
      }

      // Traverse open or captured ShadowRoots (e.g. Coral Talk comments, web components)
      if (rootNode.querySelectorAll) {
        const allEls = rootNode.querySelectorAll('*');
        for (let i = 0; i < allEls.length; i++) {
          const sr = allEls[i].shadowRoot || __hudShadowRoots.get(allEls[i]);
          if (sr) scanRoot(sr);
        }
      }
    }

    scanRoot(document.body);
    if (!viewportOnly) {
      items.sort(function(a, b) {
        return (a.inViewport === b.inViewport) ? 0 : (a.inViewport ? -1 : 1);
      });
    }
    return items;
  }

  function applyTranslatedValueToItem(item, translatedTrimmed) {
    if (!item || !item.node || !translatedTrimmed) return;
    if (item.type === 'text') {
      if (!item.node.isConnected) return;
      const orig = item.origText;
      const leadMatch = orig.match(/^\s*/);
      const trailMatch = orig.match(/\s*$/);
      const lead = leadMatch ? leadMatch[0] : '';
      const trail = trailMatch ? trailMatch[0] : '';
      item.node.nodeValue = lead + translatedTrimmed + trail;
      translatedNodesSet.add(item.node);
    } else if (item.type === 'attr') {
      if (!item.node.isConnected) return;
      item.node.setAttribute(item.attrName, translatedTrimmed);
      translatedAttrNodesSet.add(item.node);
    }
  }

  window.__hudOnPageBatchTranslated = function(batchId, translatedArray) {
    const job = pendingBatches.get(batchId);
    if (!job) return;
    pendingBatches.delete(batchId);
    if (pendingBatches.size === 0) {
      pageTranslateLoading = false;
      updateChromeTranslateBarUi();
    }
    if (!pageTranslateActive || job.targetLang !== activeTargetLang || !Array.isArray(translatedArray)) return;

    for (let i = 0; i < job.uniqueStrings.length; i++) {
      const origTrimmed = job.uniqueStrings[i];
      const tr = typeof translatedArray[i] === 'string' && translatedArray[i].trim()
        ? translatedArray[i].trim()
        : origTrimmed;
      clientTransCache.set(job.targetLang + '|' + origTrimmed, tr);
      const targets = job.groupedItems[i] || [];
      for (let j = 0; j < targets.length; j++) {
        applyTranslatedValueToItem(targets[j], tr);
      }
    }
  };

  function runTranslationPass(viewportOnly) {
    if (!pageTranslateActive || isInternal || !document.body) return;
    const items = collectTranslatableItems(viewportOnly);
    if (items.length === 0) {
      if (pendingBatches.size === 0) {
        pageTranslateLoading = false;
        updateChromeTranslateBarUi();
      }
      return;
    }

    const uncachedMap = new Map(); // origTrimmed -> [items]
    for (let i = 0; i < items.length; i++) {
      const it = items[i];
      const cKey = activeTargetLang + '|' + it.trimmed;
      if (clientTransCache.has(cKey)) {
        applyTranslatedValueToItem(it, clientTransCache.get(cKey));
      } else {
        let list = uncachedMap.get(it.trimmed);
        if (!list) {
          list = [];
          uncachedMap.set(it.trimmed, list);
        }
        list.push(it);
      }
    }

    const uniqueKeys = Array.from(uncachedMap.keys());
    if (uniqueKeys.length === 0) {
      if (pendingBatches.size === 0) {
        pageTranslateLoading = false;
        updateChromeTranslateBarUi();
      }
      return;
    }

    if (!window.HudBridge || typeof window.HudBridge.translatePageBatch !== 'function') return;

    pageTranslateLoading = true;
    updateChromeTranslateBarUi();

    const BATCH_SIZE = 32;
    const MAX_BATCHES_PER_PASS = viewportOnly ? 4 : 14;
    let batchesSent = 0;

    for (let start = 0; start < uniqueKeys.length && batchesSent < MAX_BATCHES_PER_PASS; start += BATCH_SIZE) {
      const sliceKeys = uniqueKeys.slice(start, start + BATCH_SIZE);
      const grouped = sliceKeys.map(k => uncachedMap.get(k));
      const batchId = 'b_' + (++translateBatchSeq) + '_' + Date.now();
      pendingBatches.set(batchId, {
        targetLang: activeTargetLang,
        uniqueStrings: sliceKeys,
        groupedItems: grouped
      });
      batchesSent++;
      try {
        window.HudBridge.translatePageBatch(JSON.stringify(sliceKeys), activeTargetLang, batchId);
      } catch (e) {
        pendingBatches.delete(batchId);
      }
    }
  }

  function startTranslateObservers() {
    if (!translateObserver && document.body) {
      let mutTimer = null;
      translateObserver = new MutationObserver(function(muts) {
        if (!pageTranslateActive) return;
        let hasNewText = false;
        for (let i = 0; i < muts.length; i++) {
          const added = muts[i].addedNodes;
          for (let j = 0; j < added.length; j++) {
            const n = added[j];
            if (n.nodeType === 3 || (n.nodeType === 1 && !TRANS_SKIP_TAGS.has(n.tagName) && !isHudOwnEl(n))) {
              hasNewText = true;
              break;
            }
          }
          if (hasNewText) break;
        }
        if (hasNewText && !mutTimer) {
          mutTimer = setTimeout(function() {
            mutTimer = null;
            if (pageTranslateActive) runTranslationPass(false);
          }, 260);
        }
      });
      translateObserver.observe(document.body, { childList: true, subtree: true });
    }
    window.removeEventListener('scroll', onTranslateScroll, true);
    window.addEventListener('scroll', onTranslateScroll, { capture: true, passive: true });
  }

  function stopTranslateObservers() {
    if (translateObserver) {
      translateObserver.disconnect();
      translateObserver = null;
    }
    window.removeEventListener('scroll', onTranslateScroll, true);
    if (translateScrollTimer) {
      clearTimeout(translateScrollTimer);
      translateScrollTimer = null;
    }
  }

  function onTranslateScroll() {
    if (!pageTranslateActive) return;
    if (translateScrollTimer) clearTimeout(translateScrollTimer);
    translateScrollTimer = setTimeout(function() {
      if (pageTranslateActive) runTranslationPass(true);
    }, 80);
  }

  function restoreOriginalDomText() {
    function restoreRoot(rootNode) {
      if (!rootNode) return;
      const walker = document.createTreeWalker(rootNode, NodeFilter.SHOW_TEXT, null, false);
      let tn;
      while ((tn = walker.nextNode())) {
        if (origTextNodeMap.has(tn)) {
          tn.nodeValue = origTextNodeMap.get(tn);
        }
        translatedNodesSet.delete(tn);
      }
      if (rootNode.querySelectorAll) {
        const attrEls = rootNode.querySelectorAll('input[placeholder], textarea[placeholder], input[type="submit"][value], input[type="button"][value], [aria-label]');
        for (let i = 0; i < attrEls.length; i++) {
          const el = attrEls[i];
          const saved = origAttrMap.get(el);
          if (saved) {
            Object.keys(saved).forEach(function(attr) {
              el.setAttribute(attr, saved[attr]);
            });
          }
          translatedAttrNodesSet.delete(el);
        }
        const allEls = rootNode.querySelectorAll('*');
        for (let i = 0; i < allEls.length; i++) {
          const sr = allEls[i].shadowRoot || __hudShadowRoots.get(allEls[i]);
          if (sr) restoreRoot(sr);
        }
      }
    }
    restoreRoot(document.body);
  }

  function closeChromeTranslateBar() {
    if (chromeTranslateMenu) { chromeTranslateMenu.remove(); chromeTranslateMenu = null; }
    if (chromeTranslateBar) { chromeTranslateBar.remove(); chromeTranslateBar = null; }
  }

  function updateChromeTranslateBarUi() {
    if (!chromeTranslateBar) return;
    const srcTab = document.getElementById('__hct_tab_src');
    const dstTab = document.getElementById('__hct_tab_dst');
    const statusDot = document.getElementById('__hct_status');
    const freshCfg = getConfig();
    const effectiveTarget = normLang(freshCfg.targetLang || activeTargetLang || 'hr') || 'hr';
    activeTargetLang = effectiveTarget;
    if (!pageTranslateActive) {
      const reDetected = detectPageSourceLanguage();
      if (reDetected) detectedSourceLang = reDetected;
    }
    const srcLabel = detectedSourceLang ? langDisplayName(detectedSourceLang) : 'Original';
    const dstLabel = langDisplayName(effectiveTarget) + (pageTranslateLoading ? ' …' : '');

    if (srcTab) {
      srcTab.textContent = srcLabel;
      srcTab.style.color = !pageTranslateActive ? '#34d399' : '#9aa0a6';
      srcTab.style.borderBottom = !pageTranslateActive ? '2.5px solid #34d399' : '2.5px solid transparent';
      srcTab.style.fontWeight = !pageTranslateActive ? '800' : '600';
    }
    if (dstTab) {
      dstTab.textContent = dstLabel;
      dstTab.style.color = pageTranslateActive ? '#34d399' : '#d4d8dc';
      dstTab.style.borderBottom = pageTranslateActive ? '2.5px solid #34d399' : '2.5px solid transparent';
      dstTab.style.fontWeight = pageTranslateActive ? '800' : '600';
    }
    if (statusDot) {
      statusDot.textContent = pageTranslateLoading ? 'Translating…' : '';
    }
  }

  function showChromeTranslateBar() {
    if (isInternal) return;
    if (!detectedSourceLang) {
      detectedSourceLang = detectPageSourceLanguage();
    }
    if (!chromeTranslateBar) {
      chromeTranslateBar = document.createElement('div');
      chromeTranslateBar.id = '__hud_chrome_translate_bar';
      chromeTranslateBar.setAttribute('translate', 'no');
      chromeTranslateBar.className = 'notranslate';
      chromeTranslateBar.style.cssText =
        'position:fixed;left:8px;right:8px;bottom:8px;z-index:2147483646;' +
        'background:#1f2228;border:1px solid #343942;border-radius:14px;padding:4px 8px 2px 10px;' +
        'display:flex;align-items:center;gap:6px;box-shadow:0 10px 28px rgba(0,0,0,0.85);' +
        'font-family:-apple-system,Roboto,sans-serif;color:#d4d8dc;';

      chromeTranslateBar.innerHTML =
        '<span style="font-size:15px;font-weight:900;color:#34d399;padding-right:2px;">Aあ</span>' +
        '<button id="__hct_tab_src" type="button" style="flex:1;height:36px;background:transparent;border:none;border-bottom:2.5px solid #34d399;color:#34d399;font-size:13px;font-weight:800;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">Original</button>' +
        '<button id="__hct_tab_dst" type="button" style="flex:1;height:36px;background:transparent;border:none;border-bottom:2.5px solid transparent;color:#d4d8dc;font-size:13px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">Hrvatski</button>' +
        '<span id="__hct_status" style="font-size:10px;color:#8a9099;white-space:nowrap;"></span>' +
        '<button id="__hct_more" type="button" title="Translate options" style="width:32px;height:34px;background:transparent;border:none;color:#d4d8dc;font-size:18px;font-weight:800;">⋮</button>' +
        '<button id="__hct_close" type="button" title="Close" style="width:32px;height:34px;background:transparent;border:none;color:#9aa0a6;font-size:18px;font-weight:800;">×</button>';

      document.documentElement.appendChild(chromeTranslateBar);

      document.getElementById('__hct_tab_src').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (chromeTranslateMenu) { chromeTranslateMenu.remove(); chromeTranslateMenu = null; }
        window.__hudRestoreInPlaceTranslation(false);
      }, true);

      document.getElementById('__hct_tab_dst').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (chromeTranslateMenu) { chromeTranslateMenu.remove(); chromeTranslateMenu = null; }
        window.__hudStartInPlaceTranslate(activeTargetLang, true);
      }, true);

      document.getElementById('__hct_more').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        toggleChromeTranslateOverflowMenu();
      }, true);

      document.getElementById('__hct_close').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (pageTranslateActive) {
          window.__hudRestoreInPlaceTranslation(true);
        } else {
          closeChromeTranslateBar();
        }
      }, true);
    }
    updateChromeTranslateBarUi();
  }

  function toggleChromeTranslateOverflowMenu() {
    if (chromeTranslateMenu) {
      chromeTranslateMenu.remove();
      chromeTranslateMenu = null;
      return;
    }
    const srcName = detectedSourceLang ? langDisplayName(detectedSourceLang) : 'this language';
    chromeTranslateMenu = document.createElement('div');
    chromeTranslateMenu.id = '__hud_chrome_translate_menu';
    chromeTranslateMenu.setAttribute('translate', 'no');
    chromeTranslateMenu.className = 'notranslate';
    chromeTranslateMenu.style.cssText =
      'position:fixed;right:10px;bottom:56px;z-index:2147483647;min-width:235px;max-width:86vw;' +
      'background:#1f2228;border:1px solid #3c424d;border-radius:14px;padding:6px;' +
      'box-shadow:0 12px 32px rgba(0,0,0,0.92);font-family:-apple-system,Roboto,sans-serif;color:#d4d8dc;';

    const menuItems = [
      { id: 'more_langs', label: '🌐  More target languages…' },
      { id: 'always_lang', label: '✓  Always translate ' + srcName, hidden: !detectedSourceLang },
      { id: 'never_lang', label: '⊘  Never translate ' + srcName, hidden: !detectedSourceLang },
      { id: 'never_site', label: '⊘  Never translate ' + (host || 'this site'), hidden: !host },
      { id: 'all_settings', label: '⚙  Translate settings & exclusions…' }
    ];

    menuItems.forEach(function(mi) {
      if (mi.hidden) return;
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.textContent = mi.label;
      btn.style.cssText =
        'display:block;width:100%;text-align:left;padding:10px 12px;border:none;border-radius:10px;' +
        'background:transparent;color:#d4d8dc;font-size:12.5px;font-weight:600;';
      btn.onclick = function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (chromeTranslateMenu) { chromeTranslateMenu.remove(); chromeTranslateMenu = null; }
        if (mi.id === 'more_langs') {
          if (window.HudBridge && window.HudBridge.openTranslateTargetPicker) {
            window.HudBridge.openTranslateTargetPicker();
          }
        } else if (mi.id === 'always_lang' && detectedSourceLang) {
          if (window.HudBridge && window.HudBridge.addAlwaysTranslateLang) {
            window.HudBridge.addAlwaysTranslateLang(detectedSourceLang);
          }
          window.__hudStartInPlaceTranslate(activeTargetLang, true);
        } else if (mi.id === 'never_lang' && detectedSourceLang) {
          if (window.HudBridge && window.HudBridge.addNeverTranslateLang) {
            window.HudBridge.addNeverTranslateLang(detectedSourceLang);
          }
          window.__hudRestoreInPlaceTranslation(true);
        } else if (mi.id === 'never_site' && host) {
          if (window.HudBridge && window.HudBridge.addNeverTranslateSite) {
            window.HudBridge.addNeverTranslateSite(host);
          }
          window.__hudRestoreInPlaceTranslation(true);
        } else if (mi.id === 'all_settings') {
          if (window.HudBridge && window.HudBridge.openTranslateSettingsFromBar) {
            window.HudBridge.openTranslateSettingsFromBar();
          }
        }
      };
      chromeTranslateMenu.appendChild(btn);
    });

    document.documentElement.appendChild(chromeTranslateMenu);
  }

  window.__hudStartInPlaceTranslate = function(targetLang, showBar) {
    if (isInternal) return;
    const nextLang = normLang(targetLang) || activeTargetLang || 'hr';
    const langChanged = nextLang !== activeTargetLang;
    activeTargetLang = nextLang;

    if (!detectedSourceLang) {
      detectedSourceLang = detectPageSourceLanguage();
    }
    if (langChanged && pageTranslateActive) {
      restoreOriginalDomText();
    }
    pageTranslateActive = true;
    if (showBar !== false) {
      showChromeTranslateBar();
    }
    updateChromeTranslateBarUi();
    startTranslateObservers();

    try {
      if (window.HudBridge && typeof window.HudBridge.notifyPageTranslateState === 'function') {
        window.HudBridge.notifyPageTranslateState(true);
      }
    } catch (e) {}

    // Translate visible viewport immediately, then remaining page blocks
    runTranslationPass(true);
    setTimeout(function() {
      if (pageTranslateActive) runTranslationPass(false);
    }, 120);
  };

  window.__hudRestoreInPlaceTranslation = function(hideBar) {
    pageTranslateActive = false;
    pageTranslateLoading = false;
    pendingBatches.clear();
    stopTranslateObservers();
    restoreOriginalDomText();
    if (hideBar) {
      closeChromeTranslateBar();
    } else {
      updateChromeTranslateBarUi();
    }
    try {
      if (window.HudBridge && typeof window.HudBridge.notifyPageTranslateState === 'function') {
        window.HudBridge.notifyPageTranslateState(false);
      }
    } catch (e) {}
  };

  // Automatic Chrome Translate detection on page load
  if (!isInternal) {
    function evaluateAutoChromeTranslate() {
      const freshCfg = getConfig();
      activeTargetLang = normLang(freshCfg.targetLang || activeTargetLang || 'hr') || 'hr';
      detectedSourceLang = detectPageSourceLanguage();

      if (freshCfg.siteAutoTranslate) {
        window.__hudStartInPlaceTranslate(activeTargetLang, true);
        return;
      }
      if (freshCfg.siteNeverTranslate) return;

      const neverList = Array.isArray(freshCfg.neverTranslateLangs) ? freshCfg.neverTranslateLangs.map(normLang) : [];
      const alwaysList = Array.isArray(freshCfg.alwaysTranslateLangs) ? freshCfg.alwaysTranslateLangs.map(normLang) : [];

      if (detectedSourceLang && detectedSourceLang === activeTargetLang) return;
      if (detectedSourceLang && neverList.indexOf(detectedSourceLang) !== -1) return;

      if (detectedSourceLang && alwaysList.indexOf(detectedSourceLang) !== -1) {
        window.__hudStartInPlaceTranslate(activeTargetLang, true);
        return;
      }
      if (freshCfg.offerToTranslate !== false && detectedSourceLang && detectedSourceLang !== activeTargetLang) {
        showChromeTranslateBar();
      }
    }

    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', function() {
        setTimeout(evaluateAutoChromeTranslate, 350);
      }, { once: true });
    } else {
      setTimeout(evaluateAutoChromeTranslate, 350);
    }
  }

  // ---------------------------------------------------------------------------
  // 9. POP-UP SELECTION TRANSLATOR (AMOLED LIGHT GRAY UI)
  // ---------------------------------------------------------------------------
  let transBtn = null;
  let transCard = null;
  let selTimer = null;
  let activeReqId = 0;

  function removeTransUi() {
    if (transBtn) { transBtn.remove(); transBtn = null; }
    if (transCard) { transCard.remove(); transCard = null; }
  }

  window.__hudOnTranslation = function(reqId, resultText) {
    if (Number(reqId) !== activeReqId) return;
    if (transBtn) { transBtn.remove(); transBtn = null; }
    if (!transCard) {
      transCard = document.createElement('div');
      transCard.id = '__hud_trans_card';
      transCard.style.cssText =
        'position:fixed;left:12px;right:12px;bottom:14px;z-index:2147483647;' +
        'background:#0a0a0a;border:1px solid #4a4e56;border-radius:16px;padding:12px 14px;' +
        'color:#c8ccd0;font-family:-apple-system,Roboto,sans-serif;box-shadow:0 12px 32px rgba(0,0,0,0.9);';
      document.documentElement.appendChild(transCard);
    }
    transCard.innerHTML =
      '<div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">' +
        '<span style="font-size:11px;font-weight:900;color:#c8ccd0;letter-spacing:0.08em;">GOOGLE TRANSLATE</span>' +
        '<div style="display:flex;gap:8px;">' +
          '<button id="__ht_copy" style="border:1px solid #4a4e56;background:#161618;color:#c8ccd0;border-radius:999px;padding:3px 10px;font-size:11px;font-weight:800;">Copy</button>' +
          '<button id="__ht_close" style="border:1px solid #4a4e56;background:#161618;color:#c8ccd0;border-radius:999px;width:24px;height:24px;font-size:13px;font-weight:900;">×</button>' +
        '</div>' +
      '</div>' +
      '<div id="__ht_body" style="font-size:14px;line-height:1.45;color:#c8ccd0;max-height:38vh;overflow-y:auto;"></div>';
    document.getElementById('__ht_body').textContent = resultText || 'Translation unavailable.';
    document.getElementById('__ht_close').onclick = removeTransUi;
    document.getElementById('__ht_copy').onclick = function() {
      try { navigator.clipboard.writeText(resultText || ''); } catch (e) {}
      if (window.HudBridge && typeof window.HudBridge.showToast === 'function') {
        window.HudBridge.showToast('Translation copied');
      }
    };
  };

  if (!isInternal) {
    document.addEventListener('selectionchange', function() {
      if (pickerActive) return;
      clearTimeout(selTimer);
      selTimer = setTimeout(function() {
        const sel = window.getSelection ? window.getSelection().toString().trim() : '';
        if (sel.length < 2 || sel.length > 900) {
          if (transBtn) { transBtn.remove(); transBtn = null; }
          return;
        }
        if (!transBtn) {
          transBtn = document.createElement('button');
          transBtn.id = '__hud_trans_btn';
          transBtn.type = 'button';
          transBtn.textContent = '🌐 Translate selection';
          transBtn.style.cssText =
            'position:fixed;right:14px;bottom:14px;z-index:2147483647;' +
            'height:36px;padding:0 14px;border-radius:999px;border:1px solid #4a4e56;' +
            'background:#0a0a0a;color:#c8ccd0;font-family:-apple-system,Roboto,sans-serif;' +
            'font-size:12px;font-weight:800;box-shadow:0 8px 24px rgba(0,0,0,0.85);';
          document.documentElement.appendChild(transBtn);
        }
        transBtn.onclick = function(ev) {
          ev.preventDefault();
          ev.stopPropagation();
          const currentSel = window.getSelection ? window.getSelection().toString().trim() : sel;
          if (!currentSel) return;
          activeReqId = Date.now();
          transBtn.textContent = 'Translating...';
          if (window.HudBridge && typeof window.HudBridge.translateSelection === 'function') {
            window.HudBridge.translateSelection(currentSel, String(activeReqId));
          }
        };
      }, 360);
    });
  }

  // ---------------------------------------------------------------------------
  // 10. READER MODE (AMOLED BLACK & LIGHT GRAY)
  // ---------------------------------------------------------------------------
  let readerFontSize = 18;
  window.__hudToggleReader = function() {
    const existing = document.getElementById('__hud_reader_overlay');
    if (existing) {
      existing.remove();
      return false;
    }
    const candidates = Array.from(document.querySelectorAll('article, main, [role="main"], .post-content, .article-content, .entry-content, body'));
    let best = document.body;
    let bestScore = 0;
    candidates.forEach(node => {
      const ps = node.querySelectorAll('p');
      let score = 0;
      ps.forEach(p => { score += (p.innerText || '').trim().length; });
      if (score > bestScore && node !== document.body) {
        bestScore = score;
        best = node;
      }
    });

    const title = (document.querySelector('h1') ? document.querySelector('h1').innerText : document.title) || '';
    const blocks = [];
    best.querySelectorAll('h2, h3, p, blockquote, li').forEach(el => {
      const txt = (el.innerText || '').trim();
      if (txt.length < 25 && el.tagName === 'P') return;
      if (txt.length === 0) return;
      blocks.push({ tag: el.tagName.toLowerCase(), text: txt });
    });

    const overlay = document.createElement('div');
    overlay.id = '__hud_reader_overlay';
    overlay.style.cssText =
      'position:fixed;inset:0;z-index:2147483645;background:#000000;color:#c8ccd0;' +
      'overflow-y:auto;padding:16px 18px 80px;font-family:Georgia,serif;';

    const bar = document.createElement('div');
    bar.style.cssText =
      'position:sticky;top:0;display:flex;justify-content:space-between;align-items:center;' +
      'background:rgba(10,10,10,0.96);border:1px solid #4a4e56;border-radius:999px;' +
      'padding:6px 10px;margin-bottom:18px;font-family:-apple-system,Roboto,sans-serif;';
    bar.innerHTML =
      '<span style="font-size:11px;font-weight:900;color:#c8ccd0;letter-spacing:0.08em;padding-left:6px;">READER MODE</span>' +
      '<div style="display:flex;gap:6px;">' +
        '<button id="__hr_dec" style="border:1px solid #4a4e56;background:#161618;color:#c8ccd0;border-radius:999px;padding:4px 10px;font-size:12px;font-weight:800;">A-</button>' +
        '<button id="__hr_inc" style="border:1px solid #4a4e56;background:#161618;color:#c8ccd0;border-radius:999px;padding:4px 10px;font-size:12px;font-weight:800;">A+</button>' +
        '<button id="__hr_exit" style="border:none;background:#c8ccd0;color:#000000;border-radius:999px;padding:4px 12px;font-size:12px;font-weight:900;">Close</button>' +
      '</div>';

    const content = document.createElement('div');
    content.id = '__hr_content';
    content.style.cssText = 'max-width:680px;margin:0 auto;font-size:' + readerFontSize + 'px;line-height:1.72;';

    const h1 = document.createElement('h1');
    h1.textContent = title;
    h1.style.cssText = 'font-family:-apple-system,Roboto,sans-serif;font-size:1.45em;line-height:1.25;color:#d6d9dd;margin-bottom:16px;';
    content.appendChild(h1);

    if (blocks.length === 0) {
      const p = document.createElement('p');
      p.textContent = (document.body.innerText || '').slice(0, 12000);
      content.appendChild(p);
    } else {
      blocks.forEach(b => {
        const node = document.createElement(b.tag === 'li' ? 'p' : b.tag);
        node.textContent = (b.tag === 'li' ? '• ' : '') + b.text;
        node.style.marginBottom = '14px';
        if (b.tag === 'h2' || b.tag === 'h3') {
          node.style.color = '#d6d9dd';
          node.style.fontFamily = '-apple-system,Roboto,sans-serif';
          node.style.marginTop = '20px';
        }
        if (b.tag === 'blockquote') {
          node.style.borderLeft = '2px solid #787d85';
          node.style.paddingLeft = '12px';
          node.style.color = '#9aa0a6';
        }
        content.appendChild(node);
      });
    }

    overlay.appendChild(bar);
    overlay.appendChild(content);
    document.documentElement.appendChild(overlay);

    document.getElementById('__hr_dec').onclick = function() {
      readerFontSize = Math.max(13, readerFontSize - 2);
      content.style.fontSize = readerFontSize + 'px';
    };
    document.getElementById('__hr_inc').onclick = function() {
      readerFontSize = Math.min(28, readerFontSize + 2);
      content.style.fontSize = readerFontSize + 'px';
    };
    document.getElementById('__hr_exit').onclick = function() {
      overlay.remove();
    };
    return true;
  };
  // ---------------------------------------------------------------------------
  // 11. TTS READER MINI-PLAYER (PARAGRAPH HIGHLIGHT + AUTO-SCROLL + SPEED)
  // ---------------------------------------------------------------------------
  let ttsBlocks = [];
  let ttsIdx = 0;
  let ttsPlaying = false;
  let ttsRate = 1.0;
  let ttsPlayerBar = null;
  let ttsRunToken = '';
  let ttsHighlightedNode = null;

  function clearTtsHighlight() {
    if (ttsHighlightedNode) {
      try {
        ttsHighlightedNode.style.removeProperty('background-color');
        ttsHighlightedNode.style.removeProperty('outline');
      } catch (e) {}
      ttsHighlightedNode = null;
    }
  }

  function updateTtsPlayerUi() {
    if (!ttsPlayerBar) return;
    const lbl = document.getElementById('__htts_info');
    const playBtn = document.getElementById('__htts_play');
    const rateBtn = document.getElementById('__htts_rate');
    if (lbl) {
      lbl.textContent = ttsBlocks.length
        ? ((ttsIdx + 1) + ' / ' + ttsBlocks.length + '  •  ' + (ttsBlocks[ttsIdx].text || '').slice(0, 42))
        : 'No text';
    }
    if (playBtn) playBtn.textContent = ttsPlaying ? '⏸' : '▶';
    if (rateBtn) rateBtn.textContent = ttsRate.toFixed(2).replace(/\.00$/, '.0') + 'x';
  }

  function speakCurrentTtsBlock() {
    if (!ttsPlaying || ttsIdx < 0 || ttsIdx >= ttsBlocks.length) {
      ttsPlaying = false;
      clearTtsHighlight();
      updateTtsPlayerUi();
      return;
    }
    clearTtsHighlight();
    const item = ttsBlocks[ttsIdx];
    if (item.el && item.el.isConnected) {
      ttsHighlightedNode = item.el;
      item.el.style.setProperty('background-color', 'rgba(52, 211, 153, 0.16)', 'important');
      item.el.style.setProperty('outline', '1px solid rgba(52, 211, 153, 0.45)', 'important');
      try { item.el.scrollIntoView({ behavior: 'smooth', block: 'center' }); } catch (e) {}
    }
    updateTtsPlayerUi();
    ttsRunToken = 'article_tts_' + Date.now() + '_' + ttsIdx;
    const langHint = (document.documentElement.getAttribute('lang') || '').trim();
    if (window.HudBridge && typeof window.HudBridge.speakArticleChunk === 'function') {
      window.HudBridge.speakArticleChunk(item.text, langHint, ttsRate, ttsRunToken);
    }
  }

  window.__hudOnArticleTtsEvent = function(utteranceId, state) {
    if (!ttsPlaying || utteranceId !== ttsRunToken) return;
    if (state === 'done') {
      if (ttsIdx + 1 < ttsBlocks.length) {
        ttsIdx++;
        speakCurrentTtsBlock();
      } else {
        ttsPlaying = false;
        clearTtsHighlight();
        updateTtsPlayerUi();
      }
    }
  };

  window.__hudStopTtsReader = function() {
    ttsPlaying = false;
    ttsRunToken = '';
    clearTtsHighlight();
    if (window.HudBridge && typeof window.HudBridge.stopArticleTts === 'function') {
      window.HudBridge.stopArticleTts();
    }
    if (ttsPlayerBar) { ttsPlayerBar.remove(); ttsPlayerBar = null; }
  };

  window.__hudToggleTtsReader = function() {
    if (isInternal) return;
    if (ttsPlayerBar) {
      window.__hudStopTtsReader();
      return;
    }
    const sel = window.getSelection ? window.getSelection().toString().trim() : '';
    ttsBlocks = [];
    if (sel.length >= 4) {
      sel.split(/\n+/).forEach(s => { if (s.trim()) ttsBlocks.push({ el: null, text: s.trim() }); });
    } else {
      const root = document.querySelector('article, main, [role="main"], .post-content, .article-content, .entry-content') || document.body;
      root.querySelectorAll('h1, h2, h3, p, blockquote, li').forEach(el => {
        if (isHudOwnEl(el)) return;
        const txt = (el.innerText || '').trim().replace(/\s+/g, ' ');
        if (txt.length >= 18) ttsBlocks.push({ el: el, text: txt });
      });
    }
    if (ttsBlocks.length === 0) {
      if (window.HudBridge && window.HudBridge.showToast) window.HudBridge.showToast('No readable text found');
      return;
    }
    ttsIdx = 0;
    ttsPlaying = true;

    ttsPlayerBar = document.createElement('div');
    ttsPlayerBar.id = '__hud_tts_player';
    ttsPlayerBar.style.cssText =
      'position:fixed;left:8px;right:8px;bottom:8px;z-index:2147483647;' +
      'background:#1f2228;border:1px solid #34d399;border-radius:14px;padding:8px 10px;' +
      'display:flex;align-items:center;gap:6px;box-shadow:0 10px 28px rgba(0,0,0,0.9);' +
      'font-family:-apple-system,Roboto,sans-serif;color:#d4d8dc;';
    ttsPlayerBar.innerHTML =
      '<button id="__htts_prev" type="button" style="width:32px;height:32px;border-radius:999px;border:1px solid #3c424d;background:#282c34;color:#d4d8dc;font-weight:800;">⏮</button>' +
      '<button id="__htts_play" type="button" style="width:36px;height:34px;border-radius:999px;border:none;background:#34d399;color:#000;font-weight:900;">⏸</button>' +
      '<button id="__htts_next" type="button" style="width:32px;height:32px;border-radius:999px;border:1px solid #3c424d;background:#282c34;color:#d4d8dc;font-weight:800;">⏭</button>' +
      '<span id="__htts_info" style="flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:11.5px;color:#d4d8dc;padding:0 4px;"></span>' +
      '<button id="__htts_rate" type="button" style="height:30px;padding:0 8px;border-radius:999px;border:1px solid #3c424d;background:#282c34;color:#34d399;font-size:11px;font-weight:800;">1.0x</button>' +
      '<button id="__htts_close" type="button" style="width:30px;height:30px;border-radius:999px;border:none;background:transparent;color:#9aa0a6;font-size:17px;font-weight:800;">×</button>';
    document.documentElement.appendChild(ttsPlayerBar);

    document.getElementById('__htts_prev').onclick = () => { if (ttsIdx > 0) { ttsIdx--; ttsPlaying = true; speakCurrentTtsBlock(); } };
    document.getElementById('__htts_next').onclick = () => { if (ttsIdx + 1 < ttsBlocks.length) { ttsIdx++; ttsPlaying = true; speakCurrentTtsBlock(); } };
    document.getElementById('__htts_play').onclick = () => {
      ttsPlaying = !ttsPlaying;
      if (ttsPlaying) speakCurrentTtsBlock();
      else {
        ttsRunToken = '';
        if (window.HudBridge && window.HudBridge.stopArticleTts) window.HudBridge.stopArticleTts();
        updateTtsPlayerUi();
      }
    };
    const rates = [1.0, 1.25, 1.5, 1.75, 2.0];
    document.getElementById('__htts_rate').onclick = () => {
      ttsRate = rates[(rates.indexOf(ttsRate) + 1) % rates.length];
      if (ttsPlaying) speakCurrentTtsBlock();
      else updateTtsPlayerUi();
    };
    document.getElementById('__htts_close').onclick = () => window.__hudStopTtsReader();

    speakCurrentTtsBlock();
  };

  // ---------------------------------------------------------------------------
  // 12. FRAMELESS HOME RSS NEWS FEED + PREVIOUS NEWS + CUSTOM CSS SUPPORT
  // ---------------------------------------------------------------------------
  (function initHomeRssFeedWidget() {
    const isHomePage = location.protocol === 'file:' && /home\.html$/i.test(location.pathname || '');
    if (!isHomePage) return;

    let visibleLimit = 15;

    function formatNewsTime(ts) {
      if (!ts || typeof ts !== 'number') return '';
      const diffMin = Math.max(0, Math.floor((Date.now() - ts) / 60000));
      if (diffMin < 1) return 'upravo';
      if (diffMin < 60) return diffMin + ' min';
      const hrs = Math.floor(diffMin / 60);
      if (hrs < 24) return hrs + ' h';
      const days = Math.floor(hrs / 24);
      return days + ' d';
    }

    function applyHomeNewsStyles(customCss) {
      let baseSt = document.getElementById('__hud_home_news_base_css');
      if (!baseSt) {
        baseSt = document.createElement('style');
        baseSt.id = '__hud_home_news_base_css';
        (document.head || document.documentElement).appendChild(baseSt);
      }
      baseSt.textContent =
        '#__hud_home_news_wrap, .hud-news-wrap {' +
        ' margin: 18px 16px 40px 16px; padding: 0; background: transparent; border: none; border-radius: 0;' +
        ' font-family: -apple-system, Roboto, sans-serif; color: inherit; box-sizing: border-box;' +
        '}' +
        '.hud-news-header {' +
        ' display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 8px; padding-bottom: 6px;' +
        ' border-bottom: 1px solid rgba(128, 128, 128, 0.18);' +
        '}' +
        '.hud-news-heading {' +
        ' font-size: 12px; font-weight: 800; letter-spacing: 0.06em; opacity: 0.85; text-transform: uppercase;' +
        '}' +
        '.hud-news-meta {' +
        ' font-size: 11px; opacity: 0.58;' +
        '}' +
        '.hud-news-actions {' +
        ' display: flex; align-items: center; gap: 6px;' +
        '}' +
        '.hud-news-pill-btn {' +
        ' height: 26px; padding: 0 9px; border-radius: 999px; border: 1px solid rgba(128, 128, 128, 0.25);' +
        ' background: transparent; color: inherit; font-size: 11px; font-weight: 700; cursor: pointer;' +
        '}' +
        '.hud-news-list {' +
        ' display: flex; flex-direction: column; gap: 0;' +
        '}' +
        '.hud-news-item {' +
        ' display: flex; align-items: flex-start; justify-content: space-between; gap: 12px;' +
        ' padding: 11px 0; background: transparent; border: none; border-bottom: 1px solid rgba(128, 128, 128, 0.14);' +
        ' border-radius: 0; text-decoration: none; color: inherit;' +
        '}' +
        '.hud-news-item:last-child { border-bottom: none; }' +
        '.hud-news-item.is-read { opacity: 0.62; }' +
        '.hud-news-text-col { flex: 1; min-width: 0; }' +
        '.hud-news-source { font-size: 10.5px; font-weight: 700; color: #34d399; margin-bottom: 3px; }' +
        '.hud-news-title { font-size: 13.5px; font-weight: 600; line-height: 1.38; color: inherit; }' +
        '.hud-news-thumb { width: 72px; height: 50px; object-fit: cover; border-radius: 8px; flex: 0 0 auto; }' +
        '.hud-news-more-btn {' +
        ' margin-top: 10px; width: 100%; height: 34px; border-radius: 999px;' +
        ' border: 1px solid rgba(128, 128, 128, 0.24); background: transparent; color: inherit;' +
        ' font-size: 12px; font-weight: 700; cursor: pointer;' +
        '}';

      let userSt = document.getElementById('__hud_home_news_custom_css');
      if (!userSt) {
        userSt = document.createElement('style');
        userSt.id = '__hud_home_news_custom_css';
        (document.head || document.documentElement).appendChild(userSt);
      }
      userSt.textContent = (typeof customCss === 'string') ? customCss : '';
    }

    function ensureHomeNewsContainer() {
      let wrap = document.getElementById('__hud_home_news_wrap');
      if (wrap) return wrap;
      if (!document.body) return null;

      wrap = document.createElement('section');
      wrap.id = '__hud_home_news_wrap';
      wrap.className = 'hud-news-wrap';

      wrap.innerHTML =
        '<div class="hud-news-header">' +
          '<div style="display:flex;align-items:center;gap:8px;min-width:0;">' +
            '<span class="hud-news-heading">Vijesti</span>' +
            '<span id="__hud_news_meta" class="hud-news-meta"></span>' +
          '</div>' +
          '<div class="hud-news-actions">' +
            '<button id="__hud_news_refresh" class="hud-news-pill-btn" type="button" title="Osvježi">↻</button>' +
            '<button id="__hud_news_archive" class="hud-news-pill-btn" type="button" title="Prethodne vijesti">Arhiva</button>' +
            '<button id="__hud_news_css" class="hud-news-pill-btn" type="button" title="Uredi CSS layout">CSS</button>' +
            '<button id="__hud_news_sources" class="hud-news-pill-btn" type="button" title="RSS izvori">+ Izvori</button>' +
          '</div>' +
        '</div>' +
        '<div id="__hud_news_list" class="hud-news-list"></div>' +
        '<button id="__hud_news_load_more" class="hud-news-more-btn" type="button" style="display:none;">↓ Učitaj starije vijesti</button>';

      document.body.appendChild(wrap);

      document.getElementById('__hud_news_refresh').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (window.HudBridge && typeof window.HudBridge.refreshHomeNews === 'function') {
          window.HudBridge.refreshHomeNews(true);
        }
      }, true);

      document.getElementById('__hud_news_archive').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (window.HudBridge && typeof window.HudBridge.openPreviousNewsDialog === 'function') {
          window.HudBridge.openPreviousNewsDialog();
        }
      }, true);

      document.getElementById('__hud_news_css').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (window.HudBridge && typeof window.HudBridge.openNewsCssEditor === 'function') {
          window.HudBridge.openNewsCssEditor();
        }
      }, true);

      document.getElementById('__hud_news_sources').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        if (window.HudBridge && typeof window.HudBridge.openNewsSourcesManager === 'function') {
          window.HudBridge.openNewsSourcesManager();
        }
      }, true);

      document.getElementById('__hud_news_load_more').addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        visibleLimit += 20;
        window.__hudRenderHomeNews();
      }, true);

      return wrap;
    }

    window.__hudRenderHomeNews = function() {
      const wrap = ensureHomeNewsContainer();
      if (!wrap) return;
      const listEl = document.getElementById('__hud_news_list');
      const metaEl = document.getElementById('__hud_news_meta');
      const moreBtn = document.getElementById('__hud_news_load_more');
      if (!listEl) return;

      let state = { enabled: true, sources: [], articles: [], readLinks: [], updatedAt: 0, customCss: '' };
      try {
        if (window.HudBridge && typeof window.HudBridge.getHomeNewsState === 'function') {
          state = JSON.parse(window.HudBridge.getHomeNewsState());
        }
      } catch (e) {}

      applyHomeNewsStyles(state.customCss || '');

      if (state.enabled === false) {
        wrap.style.display = 'none';
        return;
      }
      wrap.style.display = 'block';

      const articles = Array.isArray(state.articles) ? state.articles : [];
      const sources = Array.isArray(state.sources) ? state.sources : [];
      const readSet = new Set(Array.isArray(state.readLinks) ? state.readLinks : []);

      if (metaEl) {
        const tStr = state.updatedAt ? formatNewsTime(Number(state.updatedAt)) : '';
        metaEl.textContent = sources.length + ' izvora' + (tStr ? (' • ' + tStr) : '');
      }

      listEl.innerHTML = '';
      if (articles.length === 0) {
        if (moreBtn) moreBtn.style.display = 'none';
        const empty = document.createElement('div');
        empty.style.cssText = 'padding:10px 0;opacity:0.65;font-size:12.5px;line-height:1.45;';
        empty.textContent = sources.length === 0
          ? 'Nema dodanih RSS portala. Dodirni "+ Izvori" i zalijepi svoje RSS linkove.'
          : 'Nema učitanih članaka. Dodirni ↻ za osvježavanje.';
        listEl.appendChild(empty);
        return;
      }

      const shownSlice = articles.slice(0, visibleLimit);
      shownSlice.forEach(function(art) {
        if (!art || !art.link || !art.title) return;
        const card = document.createElement('a');
        card.href = art.link;
        card.className = 'hud-news-item' + (readSet.has(art.link) ? ' is-read' : '');
        card.addEventListener('click', function() {
          try {
            if (window.HudBridge && typeof window.HudBridge.markNewsArticleOpened === 'function') {
              window.HudBridge.markNewsArticleOpened(art.link, art.title, art.source || '', Number(art.pubTs || 0));
            }
          } catch (e) {}
        });

        const textCol = document.createElement('div');
        textCol.className = 'hud-news-text-col';

        const topMeta = document.createElement('div');
        topMeta.className = 'hud-news-source';
        const timeLbl = formatNewsTime(Number(art.pubTs || 0));
        topMeta.textContent = (art.source || 'RSS') + (timeLbl ? (' • ' + timeLbl) : '');

        const titleEl = document.createElement('div');
        titleEl.className = 'hud-news-title';
        titleEl.textContent = art.title;

        textCol.appendChild(topMeta);
        textCol.appendChild(titleEl);
        card.appendChild(textCol);

        if (art.image && /^https?:\/\//i.test(art.image)) {
          const thumb = document.createElement('img');
          thumb.src = art.image;
          thumb.loading = 'lazy';
          thumb.className = 'hud-news-thumb';
          thumb.onerror = function() { thumb.style.display = 'none'; };
          card.appendChild(thumb);
        }

        listEl.appendChild(card);
      });

      if (moreBtn) {
        if (articles.length > visibleLimit) {
          const remaining = articles.length - visibleLimit;
          moreBtn.textContent = '↓ Učitaj starije vijesti (' + remaining + ' preostalo)';
          moreBtn.style.display = 'block';
        } else {
          moreBtn.style.display = 'none';
        }
      }
    };

    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', function() {
        window.__hudRenderHomeNews();
        if (window.HudBridge && typeof window.HudBridge.refreshHomeNews === 'function') {
          window.HudBridge.refreshHomeNews(false);
        }
      }, { once: true });
    } else {
      window.__hudRenderHomeNews();
      if (window.HudBridge && typeof window.HudBridge.refreshHomeNews === 'function') {
        window.HudBridge.refreshHomeNews(false);
      }
    }
  })();

})();
