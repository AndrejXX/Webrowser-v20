// Web Browser v101.0 (Turbo Core)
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

  if (isSubFrame && !isBuiltinHomeFile) {
    try {
      const subHost = (location.hostname || '').replace(/^www\./, '').toLowerCase();
      if (window.HudBridge && typeof window.HudBridge.shouldSkipSubframe === 'function'
          && window.HudBridge.shouldSkipSubframe(subHost)) {
        return;
      }
    } catch (e) {}
  }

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
          }, 450);
        });
        cObs.observe(document.body, { childList: true, subtree: true });
        setTimeout(function() { cObs.disconnect(); }, 6000);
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
    const budgetMs = 8;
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
    const vh = (window.innerHeight || 820) + 280;
    const t0 = performance.now();
    const budget = maxMs || 45;

    // Disable temporary early-dark fallback CSS synchronously while measuring true original colors
    const et = document.getElementById('__hud_early_text');
    let keepEtAfter = (document.readyState === 'loading' || hasPendingStylesheets());
    if (et) {
      et.disabled = true;
    }

    // PHASE 1: Fast zero-thrash partition of visible viewport containers vs offscreen/hidden subtrees
    const vpQueue = [];
    if (darkGenMap.get(document.body) !== gen) {
      darkenNode(document.body, false);
      darkGenMap.set(document.body, gen);
    }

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
          darkQueue.push([el, false]);
          return;
        }
        if (r.height > 0 && (r.top > vh || r.bottom < -160)) {
          darkQueue.push([el, false]);
          return;
        }
        const kids = el.children;
        const isContainerWrapper = kids && kids.length >= 1 && (r.height > vh * 1.15 || el.tagName === 'TABLE' || el.tagName === 'TBODY');
        if (depth < 6 && isContainerWrapper) {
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
  function markHudUserScrolling() {
    if (!hudDarkApplied) return;
    hudScrollPauseUntil = performance.now() + 120;
    if (!hudScrollResumeTimer && darkQueue.length > darkQueueIdx) {
      hudScrollResumeTimer = setTimeout(function() {
        hudScrollResumeTimer = null;
        if (hudDarkApplied && darkQueue.length > darkQueueIdx && !darkQueueRaf) {
          darkQueueRaf = requestAnimationFrame(processDarkQueue);
        }
      }, 130);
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
  let lastKnownSheetCount = 0;
  const darkInitTimestamp = performance.now();
  const hookedStylesheets = new WeakSet();

  function hookStylesheetLink(linkEl) {
    if (!linkEl || linkEl.tagName !== 'LINK' || hookedStylesheets.has(linkEl)) return;
    const rel = (linkEl.rel || '').toLowerCase();
    const asAttr = (linkEl.getAttribute('as') || '').toLowerCase();
    if (rel !== 'stylesheet' && !(rel === 'preload' && asAttr === 'style' && linkEl.hasAttribute('onload'))) return;
    hookedStylesheets.add(linkEl);
    const onCssDone = function() {
      if (!hudDarkDesired || isInternal) return;
      scheduleStyleRescan();
    };
    linkEl.addEventListener('load', onCssDone, { once: true });
    linkEl.addEventListener('error', onCssDone, { once: true });
  }

  function hasPendingStylesheets() {
    // Hard cap at 420ms so slow/deferred stylesheets never stall page reveal!
    if ((performance.now() - darkInitTimestamp) > 420) return false;
    try {
      const links = document.head ? document.head.querySelectorAll('link[rel="stylesheet"], link[rel="preload"][as="style"][onload]') : [];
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
    requestAnimationFrame(function() {
      try {
        if (window.HudBridge && typeof window.HudBridge.onDarkReady === 'function') {
          window.HudBridge.onDarkReady();
        }
      } catch (e) {}
    });
  }

  function bumpDarkGenAndRescan(viewportBudgetMs, allowReveal) {
    if (!hudDarkApplied || !document.body) return;
    currentDarkGen++;
    cancelDarkQueue();
    ensureBaseDarkStyleInDoc(document);
    lastKnownSheetCount = document.styleSheets ? document.styleSheets.length : 0;
    darkenViewportFirst(viewportBudgetMs || (allowReveal ? 48 : 28));
    startDarkObserver();
    if (allowReveal) {
      removePreDarkShield();
      notifyNativeDarkReady(false);
    }
  }

  function sweepUndarkenedViewport(budgetMs) {
    if (!hudDarkApplied || !document.body) return;
    const curSheets = document.styleSheets ? document.styleSheets.length : 0;
    if (curSheets !== lastKnownSheetCount) {
      bumpDarkGenAndRescan(budgetMs || 40, true);
      return;
    }
    darkenViewportFirst(budgetMs || 24);
  }

  function scheduleStyleRescan() {
    if (!hudDarkDesired || isInternal) return;
    if (styleRescanCount >= 12 || fullRescanTimer) return;
    styleRescanCount++;
    fullRescanTimer = setTimeout(function() {
      fullRescanTimer = null;
      const domReady = document.readyState !== 'loading';
      const cssReady = !hasPendingStylesheets();
      if (hudDarkApplied && document.body) {
        bumpDarkGenAndRescan(42, domReady && cssReady);
      } else if (hudDarkDesired && document.body && domReady) {
        window.__hudRefreshDark();
      }
    }, 16);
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
      if (node.tagName === 'STYLE' || (node.tagName === 'LINK' && (node.rel || '').toLowerCase() === 'stylesheet')) {
        if (node.tagName === 'LINK') {
          hookStylesheetLink(node);
        }
        scheduleStyleRescan();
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
        for (let i = 0; i < mutations.length; i++) {
          const added = mutations[i].addedNodes;
          for (let j = 0; j < added.length; j++) {
            const n = added[j];
            if (n.nodeType === 1 && !SKIP_TAGS.has(n.tagName) && (n.tagName === 'IFRAME' || darkGenMap.get(n) !== gen)) {
              darkPendingNodes.add(n);
            }
          }
        }
        if (darkPendingNodes.size > 0 && !darkRafScheduled) {
          darkRafScheduled = true;
          requestAnimationFrame(flushDarkPending);
        }
      });
      // Observe ONLY childList (NO attributes on body subtree!) for 60fps scrolling
      darkObserver.observe(document.body, { childList: true, subtree: true });
    }
    if (document.head) {
      try {
        const existingLinks = document.head.querySelectorAll('link[rel="stylesheet"], link[rel="preload"][as="style"][onload]');
        for (let li = 0; li < existingLinks.length; li++) {
          hookStylesheetLink(existingLinks[li]);
        }
      } catch (e) {}
    }
    if (!headObserver && document.head) {
      headObserver = new MutationObserver(function(mutations) {
        if (!hudDarkDesired || styleRescanCount >= 12) return;
        let trigger = false;
        for (let i = 0; i < mutations.length; i++) {
          const m = mutations[i];
          if (m.type === 'attributes') {
            const t = m.target;
            if (t && !isHudOwnEl(t) && (t.tagName === 'LINK' || t.tagName === 'STYLE')) {
              if (t.tagName === 'LINK') hookStylesheetLink(t);
              trigger = true;
            }
            continue;
          }
          const added = m.addedNodes;
          for (let j = 0; j < added.length; j++) {
            const n = added[j];
            if (n.nodeType === 1 && !isHudOwnEl(n) && (n.tagName === 'STYLE' || n.tagName === 'LINK')) {
              if (n.tagName === 'LINK') hookStylesheetLink(n);
              trigger = true;
            }
          }
        }
        if (trigger) {
          scheduleStyleRescan();
        }
      });
      // Observe ONLY document.head (NEVER document.documentElement or class!)
      headObserver.observe(document.head, {
        childList: true,
        subtree: true,
        attributes: true,
        attributeFilter: ['rel', 'media', 'disabled', 'href']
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
      lastKnownSheetCount = document.styleSheets ? document.styleSheets.length : 0;
      darkenViewportFirst(50);
      removePreDarkShield();
      notifyNativeDarkReady(false);
    } else if (document.body) {
      darkenViewportFirst(25);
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
      bumpDarkGenAndRescan(domReady ? 48 : 24, domReady && cssReady && document.body.children.length > 0);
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
    const curSheets = document.styleSheets ? document.styleSheets.length : 0;
    if (!darkReadyNotified || curSheets !== lastKnownSheetCount) {
      bumpDarkGenAndRescan(55, true);
    } else {
      sweepUndarkenedViewport(24);
      removePreDarkShield();
    }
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
      bumpDarkGenAndRescan(55, true);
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
              if (window.__hudPickerActive) {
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
        }, 450);
      });
      socObs.observe(document.body || document.documentElement, { childList: true, subtree: true });
      setTimeout(function() { socObs.disconnect(); }, 8000);
    }
  }

  window.addEventListener('pageshow', function(ev) {
    try {
      if (ev && ev.persisted) {
        removePreDarkShield();
        if (hudHasActiveStylus) ensureStylusAtEndOfDom();
        notifyNativeDarkReady(true);
        if (hudDarkApplied && document.body) {
          setTimeout(function() { sweepUndarkenedViewport(20); }, 40);
        }
        return;
      }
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
        if (hudDarkApplied && document.body) sweepUndarkenedViewport(28);
      }, 160);
      setTimeout(function() {
        if (hudBlockEmbeds && document.body) sweepBlockedEmbeds(document.body);
        if (hudDarkApplied && document.body) sweepUndarkenedViewport(24);
      }, 900);
      setTimeout(function() {
        if (headObserver) {
          headObserver.disconnect();
          headObserver = null;
        }
      }, 5000);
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

  window.__hudCore = {
    host: host,
    isInternal: isInternal,
    isHudOwnEl: isHudOwnEl,
    applyBlockedSelectors: applyBlockedSelectors,
    applyDarkRules: applyDarkRules,
    VIDEO_NOISE_RE: VIDEO_NOISE_RE,
    __hudDetectedVideoUrls: __hudDetectedVideoUrls
  };

  if (!isInternal) {
    try {
      if (sessionStorage.getItem('__hud_reopen_picker_on_load') === '1') {
        sessionStorage.removeItem('__hud_reopen_picker_on_load');
        setTimeout(function() {
          if (typeof window.__hudStartPicker === 'function') {
            window.__hudStartPicker();
          } else if (window.HudBridge && typeof window.HudBridge.requestToolsAndStartPicker === 'function') {
            window.HudBridge.requestToolsAndStartPicker();
          }
        }, 120);
      }
    } catch (e) {}
  }
})();
