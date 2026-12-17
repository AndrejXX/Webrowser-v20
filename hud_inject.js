// Web Browser v102.0 (Ultra-Lite Core)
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

  // Protect HTML5 video players, seek bars, sliders & horizontal carousels from native edge-swipe / pull-down gestures
  if (!isBuiltinHomeFile) {
    try {
      const __hudMediaSliderRe = /video|player|seek|scrub|progress|slider|timeline|range|volume|ytp-|vjs-|jw-|plyr|shaka|brid|carousel|swiper/i;
      const __hudShouldSuppressGesture = function(target) {
        let el = target && target.nodeType === 1 ? target : (target && target.parentElement ? target.parentElement : null);
        let depth = 0;
        while (el && depth < 7) {
          const tag = (el.tagName || '').toUpperCase();
          if (tag === 'VIDEO' || tag === 'AUDIO' || tag === 'CANVAS' || tag === 'SELECT') return true;
          if (tag === 'INPUT') {
            const tp = (el.type || '').toLowerCase();
            if (tp === 'range') return true;
          }
          const role = el.getAttribute ? (el.getAttribute('role') || '').toLowerCase() : '';
          if (role === 'slider' || role === 'progressbar') return true;
          const cls = typeof el.className === 'string' ? el.className : '';
          const idStr = el.id || '';
          if ((cls && __hudMediaSliderRe.test(cls)) || (idStr && __hudMediaSliderRe.test(idStr))) return true;
          if (depth < 4 && el !== document.documentElement && el !== document.body && el.scrollWidth > el.clientWidth + 14) {
            try {
              const ox = window.getComputedStyle(el).overflowX;
              if (ox === 'auto' || ox === 'scroll') return true;
            } catch (e) {}
          }
          el = el.parentElement;
          depth++;
        }
        return false;
      };
      document.addEventListener('touchstart', function(ev) {
        try {
          if (window.HudBridge && typeof window.HudBridge.setWebTouchSuppressGestures === 'function') {
            if (__hudShouldSuppressGesture(ev.target)) {
              window.HudBridge.setWebTouchSuppressGestures(true);
            }
          }
        } catch (e) {}
      }, { capture: true, passive: true });
      const __hudClearSuppress = function() {
        try {
          if (window.HudBridge && typeof window.HudBridge.setWebTouchSuppressGestures === 'function') {
            window.HudBridge.setWebTouchSuppressGestures(false);
          }
        } catch (e) {}
      };
      document.addEventListener('touchend', __hudClearSuppress, { capture: true, passive: true });
      document.addEventListener('touchcancel', __hudClearSuppress, { capture: true, passive: true });
    } catch (e) {}
  }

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
    function matchesAntiAdWallText(str) {
      if (!str) return false;
      return str.indexOf('Please allow ads on this site') !== -1
          || str.indexOf('html-load.com is tainted') !== -1
          || str.indexOf('First party stylesheet error') !== -1
          || str.indexOf('Allow first party stylesheet') !== -1
          || str.indexOf('First party script error') !== -1
          || str.indexOf('Allow first party script') !== -1
          || str.indexOf('Allow Ads to Continue') !== -1
          || str.indexOf('error-report.com') !== -1;
    }

    function hideWallTarget(el) {
      let cur = el;
      for (let depth = 0; depth < 4 && cur && cur !== document.body && cur !== document.documentElement; depth++) {
        const cs = getComputedStyle(cur);
        const r = cur.getBoundingClientRect ? cur.getBoundingClientRect() : null;
        const coversScreen = r && r.width >= window.innerWidth * 0.7 && r.height >= window.innerHeight * 0.5;
        if (cs.position === 'fixed' || cs.position === 'absolute' || coversScreen) {
          cur.style.setProperty('display', 'none', 'important');
          cur.style.setProperty('visibility', 'hidden', 'important');
          cur.style.setProperty('pointer-events', 'none', 'important');
          return;
        }
        cur = cur.parentElement;
      }
      el.style.setProperty('display', 'none', 'important');
      el.style.setProperty('visibility', 'hidden', 'important');
      el.style.setProperty('pointer-events', 'none', 'important');
    }

    function cleanAdShieldWall() {
      try {
        const bodyTxt = document.body ? (document.body.innerText || '') : '';
        if (!matchesAntiAdWallText(bodyTxt)) return;
        const candidates = document.querySelectorAll('div, section, aside, dialog, iframe, p, pre');
        for (let i = 0; i < candidates.length; i++) {
          const el = candidates[i];
          if (!el || isHudOwnEl(el)) continue;
          const txt = el.innerText || '';
          if (txt.length > 0 && txt.length < 4000 && matchesAntiAdWallText(txt)) {
            hideWallTarget(el);
          }
        }
        if (document.documentElement) document.documentElement.style.setProperty('overflow', 'auto', 'important');
        if (document.body) document.body.style.setProperty('overflow', 'auto', 'important');
      } catch (e) {}
    }

    document.addEventListener('DOMContentLoaded', cleanAdShieldWall, { once: true });
    window.addEventListener('load', function() {
      cleanAdShieldWall();
      setTimeout(cleanAdShieldWall, 500);
      setTimeout(cleanAdShieldWall, 1500);
      setTimeout(cleanAdShieldWall, 3200);
    }, { once: true });

    try {
      const wallObsTarget = document.documentElement || document.body;
      if (wallObsTarget && typeof MutationObserver === 'function') {
        let wallTimer = null;
        const wallObs = new MutationObserver(function() {
          if (wallTimer) return;
          wallTimer = setTimeout(function() {
            wallTimer = null;
            cleanAdShieldWall();
          }, 180);
        });
        wallObs.observe(wallObsTarget, { childList: true, subtree: true });
        setTimeout(function() { wallObs.disconnect(); }, 12000);
      }
    } catch (e) {}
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
  // 3f. WEBRTC IP-LEAK & FINGERPRINT SHIELD (ZERO-OVERHEAD PRIVACY GUARD)
  // ---------------------------------------------------------------------------
  if (cfg.privacyShield && !isInternal && !__hudIsStrictAntiTaintHost) {
    try {
      const blockedRtc = function() {
        throw new Error('WebRTC blocked by Privacy Shield');
      };
      try { Object.defineProperty(window, 'RTCPeerConnection', { value: blockedRtc, configurable: true, writable: false }); } catch (e) {}
      try { Object.defineProperty(window, 'webkitRTCPeerConnection', { value: blockedRtc, configurable: true, writable: false }); } catch (e) {}
      try { Object.defineProperty(window, 'mozRTCPeerConnection', { value: blockedRtc, configurable: true, writable: false }); } catch (e) {}
      if (navigator.mediaDevices && typeof navigator.mediaDevices.enumerateDevices === 'function') {
        try {
          navigator.mediaDevices.enumerateDevices = function() { return Promise.resolve([]); };
        } catch (e) {}
      }
      try { Object.defineProperty(navigator, 'hardwareConcurrency', { get: function() { return 4; }, configurable: true }); } catch (e) {}
      try { Object.defineProperty(navigator, 'deviceMemory', { get: function() { return 4; }, configurable: true }); } catch (e) {}
      const fpNoise = ((Math.floor(Math.random() * 3) + 1) | 0);
      const origToDataUrl = HTMLCanvasElement.prototype.toDataURL;
      if (typeof origToDataUrl === 'function' && !origToDataUrl.__hudFpWrapped) {
        HTMLCanvasElement.prototype.toDataURL = function() {
          try {
            if (this.width > 0 && this.height > 0 && this.width <= 400 && this.height <= 400) {
              const ctx = this.getContext && this.getContext('2d');
              if (ctx && typeof ctx.getImageData === 'function') {
                const img = ctx.getImageData(0, 0, 1, 1);
                if (img && img.data && img.data.length >= 4) {
                  img.data[0] = (img.data[0] ^ fpNoise) & 255;
                  ctx.putImageData(img, 0, 0);
                }
              }
            }
          } catch (e) {}
          return origToDataUrl.apply(this, arguments);
        };
        HTMLCanvasElement.prototype.toDataURL.__hudFpWrapped = true;
      }
    } catch (e) {}
  }

  // ---------------------------------------------------------------------------
  // 4. ULTRA-LITE CORE DARK DISPATCHER + SOCIAL EMBEDS STRIPPER
  //    (Full Custom JS Dark loads on-demand from hud_dark.js ONLY when needed!)
  // ---------------------------------------------------------------------------
  function isHudOwnEl(el) {
    if (!el || el.nodeType !== 1) return false;
    if (el.id && el.id.startsWith('__hud_')) return true;
    return Boolean(el.closest && el.closest('[id^="__hud_"]'));
  }

  let hudDarkBgStyle = (cfg.darkBgStyle === 'black') ? 'black' : 'gray';

  function coreRemovePreDarkAndNotify() {
    const pre = document.getElementById('__hud_pre_dark');
    if (pre) pre.remove();
    if (!isSubFrame) {
      requestAnimationFrame(function() {
        try {
          if (window.HudBridge && typeof window.HudBridge.onDarkReady === 'function') {
            window.HudBridge.onDarkReady();
          }
        } catch (e) {}
      });
    }
  }

  function ensureCoreExport() {
    window.__hudCore = {
      host: host,
      isInternal: isInternal,
      isSubFrame: isSubFrame,
      cfg: cfg,
      getConfig: getConfig,
      isHudOwnEl: isHudOwnEl,
      hudDarkBgStyle: hudDarkBgStyle,
      __hudShadowRoots: __hudShadowRoots,
      activeHudDarkRules: activeHudDarkRules,
      applyBlockedSelectors: applyBlockedSelectors,
      applyDarkRules: applyDarkRules,
      hudBlockEmbeds: hudBlockEmbeds,
      sweepBlockedEmbeds: sweepBlockedEmbeds,
      startEmbedObserver: startEmbedObserver,
      ensureStylusAtEndOfDom: ensureStylusAtEndOfDom,
      getHudHasActiveStylus: function() { return hudHasActiveStylus; },
      VIDEO_NOISE_RE: VIDEO_NOISE_RE,
      __hudDetectedVideoUrls: __hudDetectedVideoUrls
    };
  }
  ensureCoreExport();

  function loadDarkModuleSync() {
    if (window.__hudDarkModuleLoaded) return true;
    try {
      if (window.HudBridge && typeof window.HudBridge.getDarkModuleCode === 'function') {
        const code = window.HudBridge.getDarkModuleCode();
        if (code && code.length > 0) {
          ensureCoreExport();
          (0, eval)(code);
          return Boolean(window.__hudDarkModuleLoaded);
        }
      }
    } catch (e) {}
    return false;
  }

  function loadTranslateModuleSync() {
    if (window.__hudTranslateModuleLoaded) return true;
    try {
      if (window.HudBridge && typeof window.HudBridge.getTranslateModuleCode === 'function') {
        const code = window.HudBridge.getTranslateModuleCode();
        if (code && code.length > 0) {
          ensureCoreExport();
          (0, eval)(code);
          return Boolean(window.__hudTranslateModuleLoaded);
        }
      }
    } catch (e) {}
    return false;
  }

  window.__hudSetDarkStyle = function(styleName) {
    hudDarkBgStyle = styleName === 'black' ? 'black' : 'gray';
    if (window.__hudCore) window.__hudCore.hudDarkBgStyle = hudDarkBgStyle;
    if (activeHudDarkRules.length > 0) applyDarkRules(activeHudDarkRules);
  };
  window.__hudSetForceDark = function(enabled, smartMode) {
    if (!enabled) {
      coreRemovePreDarkAndNotify();
      return 'off';
    }
    if (loadDarkModuleSync() && typeof window.__hudSetForceDark === 'function' && window.__hudDarkModuleLoaded) {
      return window.__hudSetForceDark(enabled, smartMode);
    }
    coreRemovePreDarkAndNotify();
    return 'off';
  };
  window.__hudOnCommitVisible = function() {
    if (!isInternal && activeHudDarkRules.length > 0) applyDarkRules(activeHudDarkRules);
    if (hudHasActiveStylus) ensureStylusAtEndOfDom();
    if (hudBlockEmbeds && document.body) {
      sweepBlockedEmbeds(document.body);
      startEmbedObserver();
    }
    if (!hudHasActiveStylus || document.readyState !== 'loading') {
      coreRemovePreDarkAndNotify();
    }
  };
  window.__hudRefreshDark = function() {
    if (!isInternal && activeHudDarkRules.length > 0) applyDarkRules(activeHudDarkRules);
    if (hudHasActiveStylus) ensureStylusAtEndOfDom();
  };
  window.__hudFinishDarkAndReveal = function() {
    if (!isInternal && activeHudDarkRules.length > 0) applyDarkRules(activeHudDarkRules);
    if (hudHasActiveStylus) ensureStylusAtEndOfDom();
    coreRemovePreDarkAndNotify();
  };
  window.__hudRevealDark = coreRemovePreDarkAndNotify;

  const isVideoHostCore = /(^|\.)(youtube\.com|youtube-nocookie\.com|youtu\.be|vimeo\.com|dailymotion\.com|twitch\.tv|brid\.tv|jwplayer\.com|jwpcdn\.com|cloudflarestream\.com|videodelivery\.net)$/i.test(host);
  const needCustomJsDarkNow = ((!hudHasActiveStylus && cfg.forceDark) || (isSubFrame && !isVideoHostCore && cfg.darkenSocialEmbeds !== false)) && !isInternal;
  if (needCustomJsDarkNow) {
    loadDarkModuleSync();
  } else if (!hudHasActiveStylus) {
    coreRemovePreDarkAndNotify();
  }

  if (isSubFrame) return;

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


  if (!isInternal) {
    let __hudTransBooted = false;
    function bootTranslateLazy() {
      if (__hudTransBooted) return;
      __hudTransBooted = true;
      loadTranslateModuleSync();
    }
    if (cfg.siteAutoTranslate) {
      document.addEventListener('DOMContentLoaded', bootTranslateLazy, { once: true });
    } else if (cfg.offerToTranslate) {
      window.addEventListener('load', function() {
        setTimeout(bootTranslateLazy, 650);
      }, { once: true });
    }
    document.addEventListener('selectionchange', function() {
      if (__hudTransBooted) return;
      try {
        const s = window.getSelection ? String(window.getSelection()).trim() : '';
        if (s.length >= 2) {
          bootTranslateLazy();
          document.dispatchEvent(new Event('selectionchange'));
        }
      } catch (e) {}
    });
  }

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

  ensureCoreExport();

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
