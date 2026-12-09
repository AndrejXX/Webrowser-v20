// Web Browser v20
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

  // Capture Shadow DOM roots (including closed shadow roots used by poll/widget applets)
  const __hudShadowRoots = new WeakMap();
  try {
    if (Element.prototype.attachShadow && !Element.prototype.attachShadow.__hudWrapped) {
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
    if (OrigAC && !OrigAC.__hudWrapped) {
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
    if (typeof window.fetch === 'function' && !window.fetch.__hudWrapped) {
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
    if (window.XMLHttpRequest && !window.XMLHttpRequest.prototype.open.__hudWrapped) {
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
      adFilterCss: [],
      stylusCss: '',
      clearUrlsEnabled: true,
      consentMaticEnabled: true,
      consentMaticMode: 'reject',
      adblockEnabled: true,
      youtubeAdSkipEnabled: true,
      hideGoogleAi: true,
      pinchZoomEnabled: true
    };
  }

  const cfg = getConfig();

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

  if (!isInternal && !isSubFrame && cfg.blockedSelectors && cfg.blockedSelectors.length > 0) {
    applyBlockedSelectors(cfg.blockedSelectors);
  }
  if (!isInternal && !isSubFrame && cfg.adFilterCss && cfg.adFilterCss.length > 0) {
    applyAdFilterCss(cfg.adFilterCss);
  }
  if (!isInternal && !isSubFrame && cfg.adblockEnabled) {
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
      'div[id^="ad_slot_"]'
    ].join(', ') + ' { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; max-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }';
    (document.head || document.documentElement).appendChild(builtinAdCss);

    function collapseLateAdSlots(root) {
      const scope = root && root.querySelectorAll ? root : document;
      try {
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
  function applyStylusCss(cssText) {
    let st = document.getElementById('__hud_stylus_css');
    if (!cssText || typeof cssText !== 'string' || !cssText.trim()) {
      if (st) st.remove();
      return;
    }
    if (!st) {
      st = document.createElement('style');
      st.id = '__hud_stylus_css';
      (document.head || document.documentElement).appendChild(st);
    }
    st.textContent = cssText;
    const pre = document.getElementById('__hud_pre_dark');
    if (pre) pre.remove();
    try {
      if (window.HudBridge && typeof window.HudBridge.onDarkReady === 'function') {
        window.HudBridge.onDarkReady();
      }
    } catch (e) {}
  }
  if (!isInternal && !isSubFrame && cfg.stylusCss) {
    applyStylusCss(cfg.stylusCss);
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
  // 3. AUTO COOKIE-BANNER KILLER (WITH MANUAL UNLOCK SUPPORT)
  // ---------------------------------------------------------------------------
  let hudManualCookieUnlock = false;

  function unlockPageScrollAndClicks() {
    try {
      const htmlSt = getComputedStyle(document.documentElement);
      if (htmlSt.overflow === 'hidden' || htmlSt.overflowY === 'hidden') {
        document.documentElement.style.setProperty('overflow', 'auto', 'important');
      }
      document.documentElement.style.setProperty('pointer-events', 'auto', 'important');
      if (document.body) {
        const bodySt = getComputedStyle(document.body);
        if (bodySt.overflow === 'hidden' || bodySt.overflowY === 'hidden') {
          document.body.style.setProperty('overflow', 'auto', 'important');
        }
        if (bodySt.position === 'fixed') {
          document.body.style.setProperty('position', 'static', 'important');
        }
        document.body.style.setProperty('pointer-events', 'auto', 'important');
        if (document.body.hasAttribute('inert')) document.body.removeAttribute('inert');
      }
    } catch (e) {}
  }

  function revealAndEnableConsentDialogsForManualClick() {
    hudManualCookieUnlock = true;
    try {
      const ks = document.getElementById('__hud_cookie_killer');
      if (ks) ks.remove();
    } catch (e) {}
    unlockPageScrollAndClicks();
    try {
      const candidates = document.querySelectorAll(
        '#onetrust-consent-sdk, #onetrust-banner-sdk, #CybotCookiebotDialog, #didomi-host, ' +
        '.qc-cmp2-container, #qc-cmp2-main, #usercentrics-root, .fc-consent-root, ' +
        '#cookie-law-info-bar, .cky-consent-container, .cc-window, .cc-banner, ' +
        '[id*="cookie" i], [class*="cookie" i], [id*="consent" i], [class*="consent" i], ' +
        '[id*="gdpr" i], [class*="gdpr" i]'
      );
      candidates.forEach(function(el) {
        if (!el) return;
        const idCls = ((el.id || '') + ' ' + (typeof el.className === 'string' ? el.className : '')).toLowerCase();
        if (/cart|kosaric|basket|drawer|sidebar|offcanvas|nav-|menu|search|login|account/i.test(idCls)) return;
        if (el.getAttribute('aria-hidden') === 'true' && !/cookie|consent|gdpr|onetrust|didomi|cmp/i.test(idCls)) return;
        if (idCls.includes('backdrop') || idCls.includes('dark-filter') || idCls.includes('underlay')) {
          el.style.setProperty('pointer-events', 'none', 'important');
          return;
        }
        el.style.setProperty('pointer-events', 'auto', 'important');
        el.style.setProperty('visibility', 'visible', 'important');
        el.style.setProperty('opacity', '1', 'important');
        if (el.hasAttribute('inert')) el.removeAttribute('inert');
        el.querySelectorAll('button, a, [role="button"], input').forEach(function(btn) {
          btn.style.setProperty('pointer-events', 'auto', 'important');
          btn.disabled = false;
        });
      });
    } catch (e) {}
  }

  window.__hudConsentManualOverride = function() {
    revealAndEnableConsentDialogsForManualClick();
  };

  if (cfg.cookieKiller && !cfg.consentMaticEnabled && !isInternal && !isSubFrame) {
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

    document.addEventListener('DOMContentLoaded', unlockPageScrollAndClicks, { once: true });
    window.addEventListener('load', function() {
      unlockPageScrollAndClicks();
      setTimeout(unlockPageScrollAndClicks, 1200);
    }, { once: true });
  }

  // ---------------------------------------------------------------------------
  // 3b. CONSENT-O-MATIC AUTO-CONSENT HANDLER WITH AUTO-YIELD FOR MANUAL CLICK
  // ---------------------------------------------------------------------------
  if (cfg.consentMaticEnabled && !isInternal && !isSubFrame) {
    const wantAccept = cfg.consentMaticMode === 'accept';
    const combinedSelector = (wantAccept ? [
      '#onetrust-accept-btn-handler',
      '#CybotCookiebotDialogBodyLevelButtonAccept', '#CybotCookiebotDialogBodyButtonAcceptAll',
      '.didomi-button-accept', '[data-testid="uc-accept-all-button"]',
      '.fc-cta-consent', '.sp_choice_type_ACCEPT_ALL',
      '#cmpwelcomebtyes', 'button[aria-label*="Accept" i]', 'button[aria-label*="Prihvati" i]'
    ] : [
      '#onetrust-reject-all-handler', '.ot-pc-refuse-all-handler',
      '#CybotCookiebotDialogBodyLevelButtonDecline',
      '.didomi-button-reject', '[data-testid="uc-deny-all-button"]',
      '.fc-cta-do-not-consent', '.sp_choice_type_REJECT_ALL',
      '#cmpwelcomebtno', '.qc-cmp2-summary-buttons button:first-child',
      'button[aria-label*="Reject" i]', 'button[aria-label*="Decline" i]',
      'button[aria-label*="Odbij" i]', 'button[aria-label*="Samo nuž" i]'
    ]).join(',');
    const consentTextRe = wantAccept
      ? /^(accept all|allow all|agree|prihvati sve|dopusti sve|slažem se)$/i
      : /^(reject all|decline all|deny all|only necessary|necessary only|odbij sve|samo nužni|samo nužni kolačići|ne prihvaćam)$/i;
    const consentContainerSel = '[id*="cookie" i], [class*="cookie" i], [id*="consent" i], [class*="consent" i], [id*="gdpr" i], [class*="gdpr" i]';

    let consentDone = false;
    let consentYielded = false;

    function isAnyConsentDialogStillVisible() {
      try {
        const modals = document.querySelectorAll(consentContainerSel);
        for (let i = 0; i < modals.length && i < 8; i++) {
          const el = modals[i];
          if (!el || el.offsetParent === null) continue;
          const r = el.getBoundingClientRect();
          if (r.width >= 180 && r.height >= 80) {
            const btns = el.querySelectorAll('button, [role="button"]');
            if (btns.length >= 1) return true;
          }
        }
      } catch (e) {}
      return false;
    }

    function yieldConsentToUser() {
      if (consentYielded) return;
      consentYielded = true;
      consentDone = true;
      revealAndEnableConsentDialogsForManualClick();
    }

    function runConsentPass(scanContainers) {
      if (consentDone || consentYielded || hudManualCookieUnlock || !document.body) return;
      try {
        const direct = document.querySelector(combinedSelector);
        if (direct && direct.offsetParent !== null) {
          direct.click();
          consentDone = true;
          setTimeout(function() {
            if (isAnyConsentDialogStillVisible()) {
              yieldConsentToUser();
            } else {
              unlockPageScrollAndClicks();
            }
          }, 900);
          return;
        }
        if (!scanContainers) return;
        const modals = document.querySelectorAll(consentContainerSel);
        for (let m = 0; m < modals.length && m < 6; m++) {
          const btns = modals[m].querySelectorAll('button, [role="button"]');
          for (let j = 0; j < btns.length && j < 18; j++) {
            const b = btns[j];
            const txt = (b.textContent || '').trim();
            if (txt && txt.length <= 36 && consentTextRe.test(txt) && b.offsetParent !== null) {
              b.click();
              consentDone = true;
              setTimeout(function() {
                if (isAnyConsentDialogStillVisible()) {
                  yieldConsentToUser();
                } else {
                  unlockPageScrollAndClicks();
                }
              }, 900);
              return;
            }
          }
        }
      } catch (e) {}
    }

    document.addEventListener('DOMContentLoaded', function() {
      runConsentPass(false);
      setTimeout(function() { runConsentPass(true); }, 650);
    }, { once: true });
    window.addEventListener('load', function() {
      runConsentPass(true);
      setTimeout(function() {
        if (!consentDone) {
          yieldConsentToUser();
        } else if (isAnyConsentDialogStillVisible()) {
          yieldConsentToUser();
        } else {
          unlockPageScrollAndClicks();
        }
      }, 1650);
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
        const p = video.parentElement;
        if (p) {
          const siblings = p.children;
          for (let i = 0; i < siblings.length; i++) {
            const sib = siblings[i];
            if (sib === video || sib.tagName === 'BUTTON') continue;
            const txt = (sib.innerText || '').trim();
            const hasPlayIcon = sib.querySelector('svg, img, button, [class*="play"]');
            if (!txt && !hasPlayIcon) {
              const cs = getComputedStyle(sib);
              if ((cs.position === 'absolute' || cs.position === 'fixed') && cs.pointerEvents !== 'none') {
                sib.style.setProperty('pointer-events', 'none', 'important');
              }
            }
          }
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
    if (!doc || doc.readyState !== 'loading') return;
    let st = doc.getElementById('__hud_early_text');
    if (!st) {
      st = doc.createElement('style');
      st.id = '__hud_early_text';
      st.textContent =
        'body, main, article, section, header, nav, aside, footer, div, ul, ol, li, ' +
        'p, h1, h2, h3, h4, h5, h6, a, span, strong, b, em, small, time, figcaption, label, td, th ' +
        '{ color: #dde1e6 !important; }';
      (doc.head || doc.documentElement).appendChild(st);
    }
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
    if (doc === document && doc.readyState === 'loading') {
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
        if (wasEtEnabled && document.readyState === 'loading') et.disabled = false;
        darkQueueRaf = requestAnimationFrame(processDarkQueue);
        return;
      }
    }
    if (wasEtEnabled && document.readyState === 'loading') et.disabled = false;
    darkQueue = [];
    darkQueueIdx = 0;
  }

  function darkenViewportFirst(maxMs) {
    if (!hudDarkApplied || !document.body) return;
    const gen = currentDarkGen;
    const vh = (window.innerHeight || 820) + 260;
    const t0 = performance.now();
    const budget = maxMs || 38;

    // Disable temporary early-text CSS synchronously while measuring true original colors
    const et = document.getElementById('__hud_early_text');
    const keepEtAfter = (document.readyState === 'loading');
    if (et) {
      if (keepEtAfter) et.disabled = true;
      else et.remove();
    }

    // PHASE 1 (READ-ONLY): Partition top-level subtrees into viewport vs offscreen with ZERO DOM writes
    // so Chromium never triggers synchronous layout thrashing!
    const vpQueue = [];
    const bodyChildren = document.body.children;
    darkenNode(document.body, false);
    darkGenMap.set(document.body, gen);

    const topScan = [];
    for (let i = 0; i < bodyChildren.length; i++) {
      const ch = bodyChildren[i];
      if (!ch || ch.nodeType !== 1 || SKIP_TAGS.has(ch.tagName) || isHudOwnEl(ch)) continue;
      topScan.push(ch);
    }

    for (let i = 0; i < topScan.length; i++) {
      const ch = topScan[i];
      let isOffscreen = false;
      try {
        const r = ch.getBoundingClientRect();
        if (r.height > 0 && (r.top > vh || r.bottom < -160)) {
          isOffscreen = true;
        }
      } catch (e) {}
      if (isOffscreen) {
        darkQueue.push([ch, false]);
      } else {
        vpQueue.push([ch, false]);
      }
    }

    // PHASE 2 (DARKEN VISIBLE VIEWPORT): Zero getBoundingClientRect() calls -> 5-10x faster!
    let qi = 0;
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
        while (qi < vpQueue.length && darkQueue.length < 25000) {
          darkQueue.push(vpQueue[qi++]);
        }
        break;
      }
    }

    if (et && keepEtAfter) {
      et.disabled = false;
    }

    if (darkQueue.length > darkQueueIdx && !darkQueueRaf) {
      darkQueueRaf = requestAnimationFrame(processDarkQueue);
    }
  }

  function enqueueDarkSubtree(rootEl, inheritedColored) {
    if (!rootEl || rootEl.nodeType !== 1) return;
    if (SKIP_TAGS.has(rootEl.tagName) || isHudOwnEl(rootEl)) return;
    if (darkQueue.length > 25000) return;
    darkQueue.push([rootEl, Boolean(inheritedColored)]);
    if (!darkQueueRaf) {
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

  function removePreDarkShield() {
    const pre = document.getElementById('__hud_pre_dark');
    if (pre) pre.remove();
  }

  function notifyNativeDarkReady() {
    if (isSubFrame || darkReadyNotified) return;
    darkReadyNotified = true;
    // Wait 2 frames so Chromium composites the darkened pixels before native cover hides!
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
    darkenViewportFirst(viewportBudgetMs || 16);
    startDarkObserver();
    if (allowReveal) {
      removePreDarkShield();
      notifyNativeDarkReady();
    }
  }

  function scheduleStyleRescan() {
    if (!hudDarkDesired || isInternal) return;
    if (styleRescanCount >= 16 || fullRescanTimer) return;
    styleRescanCount++;
    fullRescanTimer = setTimeout(function() {
      fullRescanTimer = null;
      const domReady = document.readyState !== 'loading';
      if (hudDarkApplied && document.body) {
        bumpDarkGenAndRescan(24, true);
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
          node.addEventListener('load', scheduleStyleRescan, { once: true });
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
      darkObserver.observe(document.body, { childList: true, subtree: true });
    }
    if (!headObserver && document.head) {
      headObserver = new MutationObserver(function(mutations) {
        if (!hudDarkDesired || styleRescanCount >= 14) return;
        for (let i = 0; i < mutations.length; i++) {
          const added = mutations[i].addedNodes;
          for (let j = 0; j < added.length; j++) {
            const n = added[j];
            if (n.nodeType === 1 && !isHudOwnEl(n) && (n.tagName === 'STYLE' || n.tagName === 'LINK')) {
              if (n.tagName === 'LINK') {
                n.addEventListener('load', scheduleStyleRescan, { once: true });
              }
              scheduleStyleRescan();
            }
          }
        }
      });
      headObserver.observe(document.head, { childList: true });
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

  window.__hudSetDarkStyle = function(styleName) {
    hudDarkBgStyle = styleName === 'black' ? 'black' : 'gray';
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

    if (domReady && document.body && document.body.children.length > 0) {
      darkenViewportFirst(26);
      removePreDarkShield();
      startDarkObserver();
      notifyNativeDarkReady();
    } else if (document.body) {
      // Still loading HTML/CSS: darken visible nodes silently while keeping __hud_pre_dark shield up!
      darkenViewportFirst(14);
      startDarkObserver();
    }
    return 'darkened';
  };

  window.__hudRefreshDark = function() {
    if (!hudDarkDesired || isInternal || !document.body) return;
    const domReady = document.readyState !== 'loading';
    if (domReady && hudDarkSmart && !hudDarkApplied && isPageAlreadyDark()) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady();
      return;
    }
    if (hudDarkApplied) {
      bumpDarkGenAndRescan(domReady ? 24 : 12, domReady && document.body.children.length > 0);
    } else {
      window.__hudSetForceDark(true, hudDarkSmart);
    }
  };

  // Failsafe called by DOC_START_DARK_JS timer if a slow streaming page hasn't fired DOMContentLoaded yet
  window.__hudRevealDark = function() {
    if (hudDarkDesired && !isInternal && document.body) {
      if (hudDarkSmart && !hudDarkApplied && isPageAlreadyDark()) {
        removePreDarkShield();
        removeEarlyTextStyle(document);
        notifyNativeDarkReady();
        return;
      }
      if (!hudDarkApplied) {
        ensureBaseDarkStyleInDoc(document);
        hudDarkApplied = true;
      }
      bumpDarkGenAndRescan(36, true);
    } else {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady();
    }
  };

  window.__hudOnCommitVisible = function() {
    if (hudBlockEmbeds && document.body) {
      sweepBlockedEmbeds(document.body);
      startEmbedObserver();
    }
    if (!hudDarkDesired || isInternal) {
      removePreDarkShield();
      removeEarlyTextStyle(document);
      notifyNativeDarkReady();
      return;
    }
    if (document.body && document.body.children.length > 0) {
      if (!hudDarkApplied) {
        ensureBaseDarkStyleInDoc(document);
        hudDarkApplied = true;
      }
      if (document.readyState !== 'loading') {
        window.__hudRefreshDark();
      } else {
        bumpDarkGenAndRescan(36, true);
      }
    }
  };

  const isVideoHost = /(^|\.)(youtube\.com|youtube-nocookie\.com|youtu\.be|vimeo\.com|dailymotion\.com|twitch\.tv|brid\.tv|jwplayer\.com|jwpcdn\.com|cloudflarestream\.com|videodelivery\.net)$/i.test(host);
  const isSocialOrPollHost = /(^|\.)(twitter\.com|x\.com|twimg\.com|instagram\.com|cdninstagram\.com|strawpoll\.com|apester\.com|datawrapper\.dwcdn\.net|flourish\.studio|typeform\.com|riddle\.com|opinionstage\.com|anketa|poll)$/i.test(host)
    || /anketa|poll|widget|embed/i.test(location.pathname || '');
  const shouldForceDarkHere = (cfg.forceDark || (isSubFrame && !isVideoHost && cfg.darkenSocialEmbeds !== false)) && !isInternal;

  if (!isInternal && !isSubFrame && cfg.forceDark && cfg.darkenSocialEmbeds !== false) {
    const notVideoIframe = ':not([data-hud-same-origin-frame="1"]):not([src*="youtube"]):not([src*="youtu.be"]):not([src*="vimeo"]):not([src*="dailymotion"]):not([src*="twitch"]):not([src*="brid.tv"]):not([src*="jwplayer"]):not([src*="cloudflarestream"]):not([src*="videodelivery"]):not([src*="video"])';
    const embedDarkCss = document.createElement('style');
    embedDarkCss.id = '__hud_social_embed_dark';
    embedDarkCss.textContent = [
      'iframe[src*="twitter.com"]' + notVideoIframe,
      'iframe[src*="x.com"]' + notVideoIframe,
      'iframe[src*="instagram.com"]' + notVideoIframe,
      'iframe[src*="anketa" i]' + notVideoIframe,
      'iframe[src*="poll" i]' + notVideoIframe,
      'iframe[src*="strawpoll"]' + notVideoIframe,
      'iframe[src*="apester"]' + notVideoIframe,
      'iframe[src*="datawrapper"]' + notVideoIframe,
      'iframe[src*="flourish"]' + notVideoIframe,
      'iframe[src*="typeform"]' + notVideoIframe,
      'iframe[src*="riddle"]' + notVideoIframe,
      'iframe[src*="opinionstage"]' + notVideoIframe,
      'iframe[id*="anketa" i]' + notVideoIframe,
      'iframe[class*="anketa" i]' + notVideoIframe,
      'iframe[id*="poll" i]' + notVideoIframe,
      'iframe[class*="poll" i]' + notVideoIframe,
      'article iframe' + notVideoIframe,
      'main iframe' + notVideoIframe,
      '.article-text iframe' + notVideoIframe,
      '.text iframe' + notVideoIframe,
      '[class*="article"] iframe' + notVideoIframe,
      '[class*="content"] iframe' + notVideoIframe,
      '[class*="embed"] iframe' + notVideoIframe,
      '[class*="poll" i] iframe' + notVideoIframe,
      '[class*="anketa" i] iframe' + notVideoIframe
    ].join(', ') + ' { color-scheme: dark !important; background-color: #16181c !important; filter: invert(0.91) hue-rotate(180deg) contrast(0.95) !important; }\n' +
    [
      'blockquote.twitter-tweet',
      'blockquote.instagram-media',
      '.twitter-tweet-rendered',
      '.instagram-media-rendered',
      '[id*="anketa" i]',
      '[class*="anketa" i]',
      '[id*="poll" i]',
      '[class*="poll" i]'
    ].join(', ') + ' { color-scheme: dark !important; background-color: #16181c !important; color: #dde1e6 !important; border-color: #2c313a !important; }';
    (document.head || document.documentElement).appendChild(embedDarkCss);
  }

  // Add clickable dark link pills to embedded Twitter/X and Instagram posts
  function extractSocialPostUrl(el) {
    if (!el) return '';
    try {
      const instaPerm = el.getAttribute('data-instgrm-permalink');
      if (instaPerm && /^https?:\/\//i.test(instaPerm)) return instaPerm.split('?')[0];
      if (el.tagName === 'BLOCKQUOTE') {
        const links = el.querySelectorAll('a[href]');
        for (let i = links.length - 1; i >= 0; i--) {
          const h = links[i].href || '';
          if (/^https?:\/\/(www\.)?(twitter\.com|x\.com)\/[^/]+\/status\/\d+/i.test(h)) return h.split('?')[0];
          if (/^https?:\/\/(www\.)?instagram\.com\/(p|reel|tv)\/[^/?#]+/i.test(h)) return h.split('?')[0];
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
      }
    } catch (e) {}
    return '';
  }

  function enhanceSocialEmbedsWithClickableLinks() {
    if (isInternal || isSubFrame || !document.body) return;
    try {
      const nodes = document.querySelectorAll(
        'blockquote.twitter-tweet, blockquote.instagram-media, iframe[src*="twitter.com"], iframe[src*="x.com"], iframe[src*="instagram.com"]'
      );
      for (let i = 0; i < nodes.length; i++) {
        const el = nodes[i];
        if (!el || el.getAttribute('data-hud-social-linked') === '1') continue;
        const postUrl = extractSocialPostUrl(el);
        if (!postUrl) continue;
        el.setAttribute('data-hud-social-linked', '1');
        const isInsta = /instagram\.com/i.test(postUrl);
        const pill = document.createElement('a');
        pill.id = '__hud_social_link_' + i;
        pill.href = postUrl;
        pill.target = '_blank';
        pill.rel = 'noopener noreferrer';
        pill.textContent = (isInsta ? '↗ Otvori objavu na Instagramu: ' : '↗ Otvori objavu na X / Twitter: ')
          + postUrl.replace(/^https?:\/\/(www\.)?/, '').slice(0, 46);
        pill.style.cssText =
          'display:inline-flex;align-items:center;gap:6px;margin:6px 0 4px 0;padding:7px 12px;' +
          'border-radius:999px;background:#1f2228;color:#38bdf8;font-family:-apple-system,Roboto,sans-serif;' +
          'font-size:12px;font-weight:700;text-decoration:none;max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;';
        if (el.parentNode) {
          el.parentNode.insertBefore(pill, el);
        }
      }
    } catch (e) {}
  }

  if (!isInternal && !isSubFrame) {
    document.addEventListener('DOMContentLoaded', enhanceSocialEmbedsWithClickableLinks, { once: true });
    window.addEventListener('load', function() {
      enhanceSocialEmbedsWithClickableLinks();
      setTimeout(enhanceSocialEmbedsWithClickableLinks, 1200);
      setTimeout(enhanceSocialEmbedsWithClickableLinks, 2800);
    }, { once: true });
  }

  if (shouldForceDarkHere) {
    window.__hudSetForceDark(true, (isSubFrame || isSocialOrPollHost) ? false : (cfg.forceDarkSmart !== false));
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
      window.__hudRefreshDark();
      setTimeout(function() {
        if (hudBlockEmbeds && document.body) sweepBlockedEmbeds(document.body);
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(16, true);
      }, 650);
      setTimeout(function() {
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(18, true);
      }, 1800);
      setTimeout(function() {
        if (hudDarkApplied && document.body) bumpDarkGenAndRescan(18, true);
      }, 4200);
    }, { once: true });
  } else {
    removePreDarkShield();
    notifyNativeDarkReady();
  }

  // Stop here inside sub-frames (iframes only run Force Dark!)
  if (isSubFrame) return;

  // ---------------------------------------------------------------------------
  // 5. CHUNKED STREAMING BLOB & DATA URL DOWNLOAD SUPPORT (NO UI FREEZE / CRASH)
  // ---------------------------------------------------------------------------
  const __hudBlobRegistry = new Map();
  let __hudLastAnchorDownloadName = '';

  try {
    if (window.URL && typeof window.URL.createObjectURL === 'function' && !window.__hudOrigCreateObjUrl) {
      window.__hudOrigCreateObjUrl = window.URL.createObjectURL.bind(window.URL);
      window.URL.createObjectURL = function(obj) {
        const u = window.__hudOrigCreateObjUrl(obj);
        if (obj instanceof Blob && typeof u === 'string') {
          __hudBlobRegistry.set(u, obj);
        }
        return u;
      };
    }
    if (window.HTMLAnchorElement && typeof window.HTMLAnchorElement.prototype.click === 'function' && !window.__hudOrigAnchorClick) {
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
  // 8. INTERACTIVE SELECTIVE ELEMENT BLOCKER (RED FRAME + EXPLICIT BLOCK BUTTON)
  // ---------------------------------------------------------------------------
  let pickerActive = false;
  let pickedEl = null;
  let highlightedEl = null;
  let pickerHistoryStack = [];
  let pickerBar = null;
  let pickerCss = null;
  let pickerTouchX = 0;
  let pickerTouchY = 0;
  let pickerTouchMoved = false;
  let pickerLastTouchTs = 0;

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
    const blockBtn = document.getElementById('__hp_block');
    if (blockBtn) {
      blockBtn.style.opacity = pickedEl ? '1' : '0.45';
    }
    const addRuleBtn = document.getElementById('__hp_add_rule');
    if (addRuleBtn) {
      addRuleBtn.style.opacity = pickedEl ? '1' : '0.45';
    }
    if (!pickedEl || !pickedEl.isConnected) {
      const infoEmpty = document.getElementById('__hud_picker_info');
      if (infoEmpty) infoEmpty.textContent = 'Tap element to highlight red';
      return;
    }
    pickedEl.setAttribute('data-hud-picked', '1');
    highlightedEl = pickedEl;
    const r = pickedEl.getBoundingClientRect();

    const info = document.getElementById('__hud_picker_info');
    if (info) {
      const tagPrefix = pickedEl.tagName === 'IFRAME' ? '[APPLET] ' : '';
      const dims = ' (' + Math.round(r.width) + '×' + Math.round(r.height) + ')';
      const sel = tagPrefix + buildCssSelector(pickedEl);
      info.textContent = (sel.length > 34 ? sel.slice(0, 34) + '…' : sel) + dims;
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
    // Pierce Shadow DOM if elementFromPoint returned a shadow host
    try {
      var guard = 0;
      while (hit && hit.shadowRoot && guard < 6) {
        var inner = hit.shadowRoot.elementFromPoint(clientX, clientY);
        if (!inner || inner === hit) break;
        hit = inner;
        guard++;
      }
    } catch (e) {}

    if (!hit || hit === document.body || hit === document.documentElement || isHudOwnEl(hit)) {
      // Fallback: find the smallest visible or empty placeholder block under (clientX, clientY)
      // including off-canvas drawers, modals, and pointer-events:none layers
      try {
        var bestBox = null;
        var bestArea = Infinity;
        var allEls = document.querySelectorAll('div, section, aside, header, nav, dialog, figure, ins, iframe');
        for (var i = 0; i < allEls.length; i++) {
          var cand = allEls[i];
          if (!cand || isHudOwnEl(cand) || cand === document.body || cand === document.documentElement) continue;
          var st = window.getComputedStyle(cand);
          if (st.display === 'none') continue;
          var r = cand.getBoundingClientRect();
          if (r.width < 20 || r.height < 20) continue;
          // Only skip exact full-viewport root layout wrappers if they are static
          if (st.position === 'static' && r.width >= window.innerWidth * 0.99 && r.height >= window.innerHeight * 0.98) continue;
          if (clientX >= r.left && clientX <= r.right && clientY >= r.top && clientY <= r.bottom) {
            var area = r.width * r.height;
            if (area < bestArea) {
              bestArea = area;
              bestBox = cand;
            }
          }
        }
        if (bestBox) hit = bestBox;
      } catch (e) {}
    }
    if (hit && !isHudOwnEl(hit) && hit !== document.body && hit !== document.documentElement) {
      pickedEl = hit;
      updatePickerHighlight();
    }
  }

  function isPickerBarTarget(target) {
    if (!pickerBar || !target) return false;
    if (target === pickerBar || pickerBar.contains(target)) return true;
    var el = target.nodeType === 1 ? target : target.parentElement;
    return Boolean(el && el.closest && el.closest('#__hud_picker_bar'));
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
  };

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
      ' outline: 3px solid #ef4444 !important;' +
      ' outline-offset: -3px !important;' +
      ' box-shadow: inset 0 0 0 3px #ef4444 !important;' +
      '}';
    (document.head || document.documentElement).appendChild(pickerCss);

    pickerBar = document.createElement('div');
    pickerBar.id = '__hud_picker_bar';
    pickerBar.style.cssText =
      'position:fixed;top:8px;left:8px;width:calc(100vw - 16px);max-width:540px;z-index:2147483647;' +
      'background:#0a0a0a;border:1px solid #ef4444;border-radius:14px;padding:10px;box-sizing:border-box;' +
      'touch-action:none;user-select:none;-webkit-user-select:none;cursor:grab;' +
      'font-family:-apple-system,Roboto,sans-serif;color:#c8ccd0;box-shadow:0 10px 30px rgba(0,0,0,0.92);';

    pickerBar.innerHTML =
      '<div id="__hp_drag_handle" style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-bottom:8px;cursor:grab;">' +
        '<span style="font-size:11.5px;font-weight:900;color:#ef4444;letter-spacing:0.06em;white-space:nowrap;">⋮⋮ ELEMENT BLOCKER</span>' +
        '<span id="__hud_picker_info" style="flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;text-align:right;font-size:10px;color:#a3a8b0;font-family:monospace;">Drag bar or tap element</span>' +
        '<button id="__hp_dock_toggle" type="button" title="Move Top / Bottom" style="flex:0 0 auto;height:22px;padding:0 7px;border-radius:999px;border:1px solid #4a4e56;background:#161618;color:#c8ccd0;font-size:10px;font-weight:800;">↕</button>' +
      '</div>' +
      '<div style="display:grid;grid-template-columns:1fr 1fr 1.05fr 1.05fr 0.85fr 0.85fr;gap:4px;">' +
        '<button id="__hp_parent" type="button" style="height:33px;border-radius:999px;border:1px solid #4a4e56;background:#161618;color:#c8ccd0;font-size:10px;font-weight:800;">Broader ↑</button>' +
        '<button id="__hp_child" type="button" style="height:33px;border-radius:999px;border:1px solid #4a4e56;background:#161618;color:#c8ccd0;font-size:10px;font-weight:800;">Narrower ↓</button>' +
        '<button id="__hp_block" type="button" style="height:33px;border-radius:999px;border:none;background:#ef4444;color:#ffffff;font-size:10.5px;font-weight:900;opacity:0.45;">Block</button>' +
        '<button id="__hp_add_rule" type="button" style="height:33px;border-radius:999px;border:1px solid #34d399;background:#102a22;color:#34d399;font-size:10px;font-weight:900;opacity:0.45;">+ Rule</button>' +
        '<button id="__hp_undo" type="button" style="height:33px;border-radius:999px;border:1px solid #4a4e56;background:#161618;color:#a3a8b0;font-size:10px;font-weight:800;">Undo</button>' +
        '<button id="__hp_done" type="button" style="height:33px;border-radius:999px;border:none;background:#c8ccd0;color:#000000;font-size:10px;font-weight:900;">Done</button>' +
      '</div>' +
      '<div id="__hp_rule_editor" style="display:none;margin-top:8px;padding-top:8px;border-top:1px solid #2b2f36;">' +
        '<div style="display:flex;gap:5px;margin-bottom:6px;align-items:center;">' +
          '<button id="__hp_mode_url" type="button" style="flex:1;height:26px;border-radius:8px;border:1px solid #34d399;background:#102a22;color:#34d399;font-size:10px;font-weight:800;">URL / Domain rule</button>' +
          '<button id="__hp_mode_css" type="button" style="flex:1;height:26px;border-radius:8px;border:1px solid #4a4e56;background:#161618;color:#a3a8b0;font-size:10px;font-weight:800;">CSS selector rule</button>' +
        '</div>' +
        '<input id="__hp_rule_input" type="text" spellcheck="false" autocomplete="off" autocapitalize="off" ' +
          'style="width:100%;box-sizing:border-box;height:34px;border-radius:8px;border:1px solid #4a4e56;background:#14161a;color:#f3f4f6;padding:0 9px;font-size:11.5px;font-family:monospace;margin-bottom:6px;user-select:text;-webkit-user-select:text;" />' +
        '<div style="display:flex;gap:6px;">' +
          '<button id="__hp_rule_cancel" type="button" style="flex:1;height:30px;border-radius:999px;border:1px solid #4a4e56;background:#161618;color:#c8ccd0;font-size:10.5px;font-weight:800;">Cancel</button>' +
          '<button id="__hp_rule_save" type="button" style="flex:1.4;height:30px;border-radius:999px;border:none;background:#34d399;color:#051b14;font-size:11px;font-weight:900;">Save to AdBlocker</button>' +
        '</div>' +
      '</div>';

    document.documentElement.appendChild(pickerBar);

    (function setupPickerBarDrag(bar) {
      let dragging = false;
      let startClientX = 0;
      let startClientY = 0;
      let startLeft = 8;
      let startTop = 8;

      function clampBarPosition(nextLeft, nextTop) {
        const rect = bar.getBoundingClientRect();
        const vw = Math.max(240, window.innerWidth || document.documentElement.clientWidth || 360);
        const vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);
        const maxLeft = Math.max(4, vw - rect.width - 4);
        const maxTop = Math.max(4, vh - rect.height - 4);
        const clampedLeft = Math.min(maxLeft, Math.max(4, nextLeft));
        const clampedTop = Math.min(maxTop, Math.max(4, nextTop));
        bar.style.left = clampedLeft + 'px';
        bar.style.top = clampedTop + 'px';
        bar.style.right = 'auto';
        bar.style.bottom = 'auto';
      }

      function beginDrag(clientX, clientY, target) {
        if (target && target.closest && target.closest('button')) return false;
        const rect = bar.getBoundingClientRect();
        dragging = true;
        startClientX = clientX;
        startClientY = clientY;
        startLeft = rect.left;
        startTop = rect.top;
        bar.style.cursor = 'grabbing';
        return true;
      }

      function moveDrag(clientX, clientY) {
        if (!dragging) return;
        clampBarPosition(startLeft + (clientX - startClientX), startTop + (clientY - startClientY));
      }

      function endDrag() {
        if (!dragging) return;
        dragging = false;
        bar.style.cursor = 'grab';
      }

      bar.addEventListener('touchstart', function(ev) {
        if (!ev.touches || ev.touches.length !== 1) return;
        const t = ev.touches[0];
        if (beginDrag(t.clientX, t.clientY, ev.target)) {
          ev.stopPropagation();
        }
      }, { capture: true, passive: true });

      bar.addEventListener('touchmove', function(ev) {
        if (!dragging || !ev.touches || ev.touches.length !== 1) return;
        ev.preventDefault();
        ev.stopPropagation();
        const t = ev.touches[0];
        moveDrag(t.clientX, t.clientY);
      }, { capture: true, passive: false });

      bar.addEventListener('touchend', function(ev) {
        if (!dragging) return;
        ev.stopPropagation();
        endDrag();
      }, { capture: true, passive: true });

      bar.addEventListener('touchcancel', endDrag, { capture: true, passive: true });

      bar.addEventListener('mousedown', function(ev) {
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
      bar.__hudCleanupDrag = function() {
        window.removeEventListener('mousemove', onWinMouseMove, true);
        window.removeEventListener('mouseup', endDrag, true);
      };

      const dockBtn = document.getElementById('__hp_dock_toggle');
      if (dockBtn) {
        dockBtn.addEventListener('click', function(ev) {
          ev.preventDefault();
          ev.stopPropagation();
          const rect = bar.getBoundingClientRect();
          const vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);
          const isUpperHalf = (rect.top + rect.height / 2) < (vh / 2);
          const targetTop = isUpperHalf ? (vh - rect.height - 12) : 8;
          clampBarPosition(rect.left, targetTop);
        }, true);
      }
    })(pickerBar);

    document.getElementById('__hp_parent').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (pickedEl && pickedEl.parentElement && pickedEl.parentElement !== document.body && pickedEl.parentElement !== document.documentElement) {
        pickerHistoryStack.push(pickedEl);
        pickedEl = pickedEl.parentElement;
        updatePickerHighlight();
      }
    }, true);

    document.getElementById('__hp_child').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (pickerHistoryStack.length > 0) {
        pickedEl = pickerHistoryStack.pop();
        updatePickerHighlight();
      }
    }, true);

    document.getElementById('__hp_block').addEventListener('click', function(ev) {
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

    function extractUrlRuleForElement(el) {
      if (!el) return '';
      var rawUrl = '';
      try {
        if (el.tagName === 'A' && el.href) rawUrl = el.href;
        else if ((el.tagName === 'IMG' || el.tagName === 'IFRAME' || el.tagName === 'SCRIPT' || el.tagName === 'VIDEO' || el.tagName === 'EMBED') && (el.currentSrc || el.src)) {
          rawUrl = el.currentSrc || el.src;
        }
        if (!rawUrl) {
          var anchor = el.closest ? el.closest('a[href]') : null;
          if (anchor && anchor.href) rawUrl = anchor.href;
        }
        if (!rawUrl) {
          var innerLink = el.querySelector ? el.querySelector('a[href], img[src], iframe[src]') : null;
          if (innerLink) rawUrl = innerLink.href || innerLink.currentSrc || innerLink.src || '';
        }
      } catch (e) {}

      if (rawUrl && /^https?:\/\//i.test(rawUrl)) {
        try {
          var u = new URL(rawUrl);
          var cleanHost = (u.hostname || '').replace(/^www\./i, '').toLowerCase();
          var path = (u.pathname || '/');
          if (path.length > 1 && path.length <= 42) {
            return '||' + cleanHost + path + '^';
          }
          return '||' + cleanHost + '^';
        } catch (e) {}
      }
      var sel = buildCssSelector(el);
      return sel ? (host + '##' + sel) : '';
    }

    function extractCssRuleForElement(el) {
      if (!el) return '';
      var sel = buildCssSelector(el);
      return sel ? (host + '##' + sel) : '';
    }

    const ruleEditorBox = document.getElementById('__hp_rule_editor');
    const ruleInputEl = document.getElementById('__hp_rule_input');
    const modeUrlBtn = document.getElementById('__hp_mode_url');
    const modeCssBtn = document.getElementById('__hp_mode_css');

    function setRuleEditorMode(mode) {
      if (!pickedEl || !ruleInputEl) return;
      if (mode === 'css') {
        ruleInputEl.value = extractCssRuleForElement(pickedEl);
        if (modeCssBtn) {
          modeCssBtn.style.borderColor = '#34d399';
          modeCssBtn.style.background = '#102a22';
          modeCssBtn.style.color = '#34d399';
        }
        if (modeUrlBtn) {
          modeUrlBtn.style.borderColor = '#4a4e56';
          modeUrlBtn.style.background = '#161618';
          modeUrlBtn.style.color = '#a3a8b0';
        }
      } else {
        ruleInputEl.value = extractUrlRuleForElement(pickedEl);
        if (modeUrlBtn) {
          modeUrlBtn.style.borderColor = '#34d399';
          modeUrlBtn.style.background = '#102a22';
          modeUrlBtn.style.color = '#34d399';
        }
        if (modeCssBtn) {
          modeCssBtn.style.borderColor = '#4a4e56';
          modeCssBtn.style.background = '#161618';
          modeCssBtn.style.color = '#a3a8b0';
        }
      }
    }

    document.getElementById('__hp_add_rule').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (!pickedEl || !ruleEditorBox || !ruleInputEl) return;
      ruleEditorBox.style.display = 'block';
      setRuleEditorMode('url');
      setTimeout(function() {
        try {
          ruleInputEl.focus();
          ruleInputEl.setSelectionRange(ruleInputEl.value.length, ruleInputEl.value.length);
        } catch (e) {}
      }, 40);
    }, true);

    if (modeUrlBtn) {
      modeUrlBtn.addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        setRuleEditorMode('url');
      }, true);
    }
    if (modeCssBtn) {
      modeCssBtn.addEventListener('click', function(ev) {
        ev.preventDefault();
        ev.stopPropagation();
        setRuleEditorMode('css');
      }, true);
    }

    document.getElementById('__hp_rule_cancel').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (ruleEditorBox) ruleEditorBox.style.display = 'none';
    }, true);

    document.getElementById('__hp_rule_save').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (!pickedEl || !ruleInputEl) return;
      const customRule = (ruleInputEl.value || '').trim();
      if (!customRule) return;
      const targetEl = pickedEl;
      const sel = buildCssSelector(targetEl);
      if (targetEl.tagName === 'IFRAME') {
        try {
          targetEl.setAttribute('data-hud-blocked-embed', '1');
          if (targetEl.hasAttribute('srcdoc')) targetEl.removeAttribute('srcdoc');
        } catch (e) {}
      }
      if (window.HudBridge && typeof window.HudBridge.addUserFilterRuleFromPicker === 'function') {
        try {
          const updated = JSON.parse(window.HudBridge.addUserFilterRuleFromPicker(customRule, host, sel || ''));
          applyBlockedSelectors(updated);
        } catch (err) {}
      } else if (window.HudBridge && typeof window.HudBridge.addBlockedSelector === 'function' && sel) {
        try {
          const updated = JSON.parse(window.HudBridge.addBlockedSelector(host, sel));
          applyBlockedSelectors(updated);
        } catch (err) {}
      }
      if (ruleEditorBox) ruleEditorBox.style.display = 'none';
      pickedEl = null;
      pickerHistoryStack = [];
      updatePickerHighlight();
    }, true);

    document.getElementById('__hp_undo').addEventListener('click', function(ev) {
      ev.preventDefault();
      ev.stopPropagation();
      if (window.HudBridge && typeof window.HudBridge.undoBlockedSelector === 'function') {
        try {
          const updated = JSON.parse(window.HudBridge.undoBlockedSelector(host));
          applyBlockedSelectors(updated);
        } catch (err) {}
      }
    }, true);

    document.getElementById('__hp_done').addEventListener('click', function(ev) {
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
      const htmlLang = normLang(document.documentElement ? document.documentElement.getAttribute('lang') : '');
      if (htmlLang && htmlLang !== 'und') return htmlLang;
      const ogLoc = document.querySelector('meta[property="og:locale"], meta[http-equiv="content-language"]');
      if (ogLoc) {
        const ml = normLang(ogLoc.getAttribute('content') || '');
        if (ml && ml !== 'und') return ml;
      }
      const sample = (document.body ? (document.body.innerText || '') : '').slice(0, 700).toLowerCase();
      if (!sample.trim()) return '';
      if (/[а-яёіїєґ]{4,}/i.test(sample)) return 'ru';
      if (/[一-鿿]{3,}/.test(sample)) return 'zh-CN';
      if (/[぀-ヿ]{3,}/.test(sample)) return 'ja';
      if (/[가-힯]{3,}/.test(sample)) return 'ko';
      if (/[؀-ۿ]{4,}/.test(sample)) return 'ar';
      if (/(the|and|that|have|with|from|this|which|their|about)/g.test(sample)) return 'en';
      if (/(und|der|die|das|nicht|mit|auf|für|von|sind)/g.test(sample)) return 'de';
      if (/(che|non|per|con|una|sono|della|questo|anche)/g.test(sample)) return 'it';
      if (/(les|des|est|pour|dans|que|sur|pas|avec|une)/g.test(sample)) return 'fr';
      if (/(los|las|por|para|con|una|como|pero|más|este)/g.test(sample)) return 'es';
      if (/(je|su|sam|smo|ste|koji|koja|koje|nije|nisu|ali|ili|za|od|do|na)/g.test(sample)) return 'hr';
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
    }, 180);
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
    const srcLabel = detectedSourceLang ? langDisplayName(detectedSourceLang) : 'Original';
    const dstLabel = langDisplayName(activeTargetLang) + (pageTranslateLoading ? ' …' : '');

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


(function(){
  function hudUnstickCmpModal(){
    try{
      var host = (location.hostname || '').toLowerCase();
      var txt = (document.body && document.body.innerText) ? document.body.innerText : '';
      if(txt.indexOf('We Care About Your Privacy') === -1 && host.indexOf('seriouseats.com') === -1) return;
      var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], a'));
      var rejectBtn = btns.find(function(b){
        var t = (b.innerText || b.textContent || '').trim().toLowerCase();
        return t === 'reject all' || t === 'decline all' || t === 'do not sell';
      });
      var acceptBtn = btns.find(function(b){
        var t = (b.innerText || b.textContent || '').trim().toLowerCase();
        return t === 'accept all' || t === 'agree';
      });
      var target = rejectBtn || acceptBtn;
      if(target && !target.dataset.hudCmpClicked){
        target.dataset.hudCmpClicked = '1';
        target.click();
      }
      // Remove/hide stuck full-screen privacy backdrops & unlock scroll/pointer-events
      var all = document.querySelectorAll('div, section, aside, dialog, [class*="consent"], [class*="privacy"], [id*="onetrust"], [id*="sp_message"]');
      for(var i=0;i<all.length;i++){
        var el = all[i];
        var st = window.getComputedStyle(el);
        var r = el.getBoundingClientRect();
        var isFullOverlay = (st.position === 'fixed' || st.position === 'sticky') && r.width > window.innerWidth * 0.75 && r.height > window.innerHeight * 0.65;
        if(isFullOverlay){
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('pointer-events', 'none', 'important');
        }
      }
      document.documentElement.style.setProperty('overflow', 'auto', 'important');
      document.documentElement.style.setProperty('overflow-y', 'auto', 'important');
      document.documentElement.style.setProperty('position', 'static', 'important');
      if(document.body){
        document.body.style.setProperty('overflow', 'auto', 'important');
        document.body.style.setProperty('overflow-y', 'auto', 'important');
        document.body.style.setProperty('position', 'static', 'important');
        document.body.style.setProperty('pointer-events', 'auto', 'important');
      }
    }catch(e){}
  }
  if(document.readyState === 'loading'){
    document.addEventListener('DOMContentLoaded', function(){ setTimeout(hudUnstickCmpModal, 400); });
  }else{
    setTimeout(hudUnstickCmpModal, 400);
  }
  setInterval(hudUnstickCmpModal, 1800);
})();


(function(){
  if (window.__hudNativeAdCleanerInstalled) return;
  window.__hudNativeAdCleanerInstalled = true;

  function hudCleanNativeAndStickyAds(){
    try {
      if (location.protocol === 'file:') return;
      var adEnabled = true;
      try {
        if (window.HudBridge && typeof window.HudBridge.isAdblockActiveForPage === 'function') {
          adEnabled = !!window.HudBridge.isAdblockActiveForPage();
        }
      } catch (e) {}
      if (!adEnabled) return;

      // 1. Hide standard ad containers, Google GPT slots, SafeFrames & sticky bottom ad wrappers
      var staticSel = [
        'ins.adsbygoogle',
        'div[id^="div-gpt-ad"]',
        'div[id^="google_ads_iframe"]',
        'iframe[id^="google_ads_iframe"]',
        'iframe[src*="safeframe.googlesyndication.com"]',
        'iframe[src*="doubleclick.net"]',
        '[data-google-query-id]',
        '[data-ad-slot]',
        '[data-ad-unit]',
        '.adsbygoogle',
        '.sticky-ad',
        '.ad-sticky',
        '.bottom-ad-banner',
        '[class*="sticky-ad"]',
        '[id*="sticky-ad"]'
      ].join(',');

      var nodes = document.querySelectorAll(staticSel);
      for (var i = 0; i < nodes.length; i++) {
        var el = nodes[i];
        if (el && !el.dataset.hudAdHidden) {
          el.dataset.hudAdHidden = '1';
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('visibility', 'hidden', 'important');
          el.style.setProperty('height', '0px', 'important');
          el.style.setProperty('min-height', '0px', 'important');
        }
      }

      // 2. Detect native/carousel ad cards (e.g., Temu / AdChoices / "Kupite odmah" / "Shop now" + adchoices badge)
      var adChoiceLinks = document.querySelectorAll(
        'a[href*="adssettings.google.com"], a[href*="doubleclick.net"], a[href*="googleadservices.com"], ' +
        'a[href*="temu.com"], a[aria-label*="AdChoices"], [title*="AdChoices"], [alt*="AdChoices"]'
      );
      for (var j = 0; j < adChoiceLinks.length; j++) {
        var link = adChoiceLinks[j];
        // Walk up to find the enclosing ad card or fixed/sticky banner container (bounded so we never hide body/main)
        var cur = link;
        var targetBox = null;
        for (var depth = 0; depth < 8 && cur && cur !== document.body && cur !== document.documentElement; depth++) {
          var tag = (cur.tagName || '').toLowerCase();
          if (tag === 'article' || tag === 'main') break;
          var st = window.getComputedStyle(cur);
          var rect = cur.getBoundingClientRect();
          if (rect.width > 180 && rect.height > 80 && rect.height < window.innerHeight * 0.78) {
            if (st.position === 'fixed' || st.position === 'sticky' ||
                cur.hasAttribute('data-google-query-id') ||
                /ad|banner|sponsor|promo|widget|slot|dfp|gpt|outbrain|taboola|criteo/i.test((cur.id || '') + ' ' + (cur.className || ''))) {
              targetBox = cur;
            } else if (!targetBox && depth >= 2) {
              targetBox = cur;
            }
          }
          cur = cur.parentElement;
        }
        if (targetBox && !targetBox.dataset.hudAdHidden) {
          targetBox.dataset.hudAdHidden = '1';
          targetBox.style.setProperty('display', 'none', 'important');
          targetBox.style.setProperty('visibility', 'hidden', 'important');
          targetBox.style.setProperty('height', '0px', 'important');
        }
      }
    } catch (e) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function(){ setTimeout(hudCleanNativeAndStickyAds, 350); });
  } else {
    setTimeout(hudCleanNativeAndStickyAds, 350);
  }
  setTimeout(hudCleanNativeAndStickyAds, 1200);
  setTimeout(hudCleanNativeAndStickyAds, 2800);

  var obsTimer = null;
  var mo = new MutationObserver(function(){
    if (obsTimer) return;
    obsTimer = setTimeout(function(){
      obsTimer = null;
      hudCleanNativeAndStickyAds();
    }, 450);
  });
  if (document.documentElement) {
    mo.observe(document.documentElement, { childList: true, subtree: true });
  }
})();


(function(){
  if (window.__hudEmptyAdCollapserInstalled) return;
  window.__hudEmptyAdCollapserInstalled = true;

  function collapseEmptyAdPlaceholders() {
    try {
      if (location.protocol === 'file:') return;
      var adEnabled = true;
      try {
        if (window.HudBridge && typeof window.HudBridge.isAdblockActiveForPage === 'function') {
          adEnabled = !!window.HudBridge.isAdblockActiveForPage();
        }
      } catch (e) {}
      if (!adEnabled) return;

      // Collapse reserved ad wrappers (billboard, dfp, banner, oglas, ad-container) that have no visible text/images
      var adContainers = document.querySelectorAll(
        '[id*="billboard"], [class*="billboard"], [id*="dfp"], [class*="dfp"], ' +
        '[id*="oglas"], [class*="oglas"], [id*="ad-slot"], [class*="ad-slot"], ' +
        '[id*="ad-wrap"], [class*="ad-wrap"], [id*="ad-banner"], [class*="ad-banner"], ' +
        '[id*="banner-ad"], [class*="banner-ad"], [data-ad], [data-dfp], [data-slot]'
      );
      for (var i = 0; i < adContainers.length; i++) {
        var el = adContainers[i];
        if (!el || el.dataset.hudEmptyCollapsed) continue;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'body' || tag === 'html' || tag === 'main' || tag === 'article') continue;
        var rect = el.getBoundingClientRect();
        if (rect.height < 40) continue;
        var textLen = (el.innerText || '').trim().length;
        var visibleImgs = 0;
        var imgs = el.querySelectorAll('img, video, canvas');
        for (var k = 0; k < imgs.length; k++) {
          var ir = imgs[k].getBoundingClientRect();
          if (ir.width > 20 && ir.height > 20) visibleImgs++;
        }
        // If container has no meaningful text and no visible media, it is an empty blocked ad placeholder
        if (textLen < 8 && visibleImgs === 0) {
          el.dataset.hudEmptyCollapsed = '1';
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('height', '0px', 'important');
          el.style.setProperty('min-height', '0px', 'important');
          el.style.setProperty('margin', '0px', 'important');
          el.style.setProperty('padding', '0px', 'important');
        }
      }
    } catch (e) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function(){ setTimeout(collapseEmptyAdPlaceholders, 400); });
  } else {
    setTimeout(collapseEmptyAdPlaceholders, 400);
  }
  setTimeout(collapseEmptyAdPlaceholders, 1300);
  setTimeout(collapseEmptyAdPlaceholders, 3000);
})();


(function(){
  if (window.__hudBottomPromoCleanerInstalled) return;
  window.__hudBottomPromoCleanerInstalled = true;

  function hudCleanFloatingAndBottomBanners() {
    try {
      if (location.protocol === 'file:') return;
      var adEnabled = true;
      try {
        if (window.HudBridge && typeof window.HudBridge.isAdblockActiveForPage === 'function') {
          adEnabled = !!window.HudBridge.isAdblockActiveForPage();
        }
      } catch (e) {}
      if (!adEnabled) return;

      var vw = Math.max(240, window.innerWidth || document.documentElement.clientWidth || 360);
      var vh = Math.max(240, window.innerHeight || document.documentElement.clientHeight || 640);

      // Scan fixed / sticky elements near bottom of viewport (common for floating guide pills & bottom banners)
      var all = document.querySelectorAll('div, section, aside, footer, a');
      for (var i = 0; i < all.length; i++) {
        var el = all[i];
        if (!el || el.dataset.hudBottomBannerHidden) continue;
        if (el.id === '__hud_picker_bar' || (el.closest && el.closest('#__hud_picker_bar'))) continue;
        var tag = (el.tagName || '').toLowerCase();
        if (tag === 'body' || tag === 'html' || tag === 'main' || tag === 'article') continue;

        var st = window.getComputedStyle(el);
        if (st.position !== 'fixed' && st.position !== 'sticky') continue;

        var r = el.getBoundingClientRect();
        // Exclude full-screen modals/drawers and main bottom/top browser chrome
        if (r.width < 120 || r.height < 28 || r.height > vh * 0.45) continue;

        var nearBottom = (r.bottom >= vh - 96) || (r.top >= vh * 0.62);
        if (!nearBottom) continue;

        var txt = ((el.innerText || el.textContent || '') + '').trim();
        var clsAndId = ((el.id || '') + ' ' + (el.className || '')).toLowerCase();
        var hasCloseBtn = Boolean(el.querySelector('button[aria-label*="close" i], button[class*="close" i], [class*="close-btn" i], [class*="dismiss" i]'))
                          || /(?:^|\s|×|✕|✖|x)(?=\s|$)/i.test(txt.split('\n')[0] || '');

        var isPromoOrAdText = /gastronomski vodič|sponzorirano|oglas|reklama|promo|sponsored|adchoices|kupite odmah/i.test(txt)
                              || /banner|promo|ad-|ads|sticky|floating|popup|modal|guide|vodic/i.test(clsAndId);

        if (isPromoOrAdText || (hasCloseBtn && r.height < 160)) {
          el.dataset.hudBottomBannerHidden = '1';
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('visibility', 'hidden', 'important');
          el.style.setProperty('opacity', '0', 'important');
          el.style.setProperty('pointer-events', 'none', 'important');
        }
      }
    } catch (e) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function(){ setTimeout(hudCleanFloatingAndBottomBanners, 300); });
  } else {
    setTimeout(hudCleanFloatingAndBottomBanners, 300);
  }
  setTimeout(hudCleanFloatingAndBottomBanners, 1000);
  setTimeout(hudCleanFloatingAndBottomBanners, 2500);
  setInterval(hudCleanFloatingAndBottomBanners, 2200);
})();


(function(){
  if (window.__hudAdIntentsCleanerInstalled) return;
  window.__hudAdIntentsCleanerInstalled = true;

  function hudCleanInlineAdIntents() {
    try {
      if (location.protocol === 'file:') return;
      var adEnabled = true;
      try {
        if (window.HudBridge && typeof window.HudBridge.isAdblockActiveForPage === 'function') {
          adEnabled = !!window.HudBridge.isAdblockActiveForPage();
        }
      } catch (e) {}
      if (!adEnabled) return;

      // 1. Google AdSense Auto Ads "Ad Intents" (blue pill chips like "Rezervacija restorana" & dotted underlined inline links)
      var intentSelectors = [
        '.google-anno',
        '.google-anno-t',
        '.google-anno-v',
        '[class*="google-anno"]',
        '[id*="google-anno"]',
        'ins.adsbygoogle-noablate',
        '.google-auto-placed',
        '[data-ad-client]',
        '[data-ad-slot]',
        '[data-google-av-cxn]',
        '[data-vignette-loaded]',
        'a[href*="/aclk?"]',
        'a[href*="googleadservices.com/pagead/aclk"]',
        'a[href*="doubleclick.net/pcs/click"]'
      ].join(',');

      var els = document.querySelectorAll(intentSelectors);
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (!el || el.dataset.hudIntentCleaned) continue;
        el.dataset.hudIntentCleaned = '1';
        var tag = (el.tagName || '').toLowerCase();
        // If it is a dotted underlined inline word in article text (like "restoranima"), unwrap it to plain text instead of deleting the word!
        if ((tag === 'a' || tag === 'span') && el.className && /google-anno/i.test(String(el.className))) {
          var isPillChip = el.querySelector('svg, img') || el.offsetHeight >= 24 && window.getComputedStyle(el).borderRadius !== '0px';
          if (isPillChip) {
            el.style.setProperty('display', 'none', 'important');
          } else {
            var txtNode = document.createTextNode(el.textContent || '');
            if (el.parentNode) el.parentNode.replaceChild(txtNode, el);
          }
        } else {
          el.style.setProperty('display', 'none', 'important');
          el.style.setProperty('visibility', 'hidden', 'important');
        }
      }

      // 2. Fallback: catch standalone pill chips injected inside paragraphs (e.g. "Rezervacija restorana" with an inline SVG/icon and rounded blue background)
      var inlineChips = document.querySelectorAll('p a, p span, p button, article a, article button');
      for (var j = 0; j < inlineChips.length; j++) {
        var chip = inlineChips[j];
        if (!chip || chip.dataset.hudIntentCleaned) continue;
        var t = (chip.textContent || '').trim();
        if (!t || t.length > 48) continue;
        var st = window.getComputedStyle(chip);
        var bg = st.backgroundColor || '';
        var br = parseFloat(st.borderRadius) || 0;
        var hasSvg = Boolean(chip.querySelector('svg'));
        var isAdIntentPhrase = /^(rezervacija restorana|saznaj više|pogledaj ponudu|kupi odmah|rezerviraj|narudžba|dostava hrane)$/i.test(t);
        if ((hasSvg && br >= 8 && bg !== 'rgba(0, 0, 0, 0)' && bg !== 'transparent') || isAdIntentPhrase) {
          chip.dataset.hudIntentCleaned = '1';
          chip.style.setProperty('display', 'none', 'important');
        }
      }
    } catch (e) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function(){ setTimeout(hudCleanInlineAdIntents, 350); });
  } else {
    setTimeout(hudCleanInlineAdIntents, 350);
  }
  setTimeout(hudCleanInlineAdIntents, 1100);
  setTimeout(hudCleanInlineAdIntents, 2400);

  var moTimer = null;
  var mo = new MutationObserver(function(){
    if (moTimer) return;
    moTimer = setTimeout(function(){
      moTimer = null;
      hudCleanInlineAdIntents();
    }, 400);
  });
  if (document.documentElement) {
    mo.observe(document.documentElement, { childList: true, subtree: true });
  }
})();


(function(){
  if (window.__hudPodcastCardFixInstalled) return;
  window.__hudPodcastCardFixInstalled = true;

  function hudFixPodcastAndBrokenArt(){
    try {
      if (location.protocol === 'file:') return;
      var host = (location.hostname || '').toLowerCase();
      if (host.indexOf('telegram.hr') === -1) return;

      // 1. Hide broken/unloaded artwork images whose alt text wraps narrowly or fails to load
      var imgs = document.querySelectorAll('img');
      for (var i = 0; i < imgs.length; i++) {
        var im = imgs[i];
        if (!im || im.dataset.hudArtFixed) continue;
        var alt = (im.getAttribute('alt') || '').trim();
        var r = im.getBoundingClientRect();
        var broken = (im.complete && im.naturalWidth === 0) || (!im.src && alt.length > 10);
        if (broken && (/artwork/i.test(alt) || (r.width > 0 && r.width < 95 && r.height > 90))) {
          im.dataset.hudArtFixed = '1';
          im.style.setProperty('display', 'none', 'important');
        }
      }

      // 2. Ensure podcast/episode cards have readable dark contrast & clean layout
      var all = document.querySelectorAll('div, section, article, aside');
      for (var j = 0; j < all.length; j++) {
        var el = all[j];
        if (!el || el.dataset.hudPodcastFixed) continue;
        var txt = (el.innerText || '').trim();
        if (txt.indexOf('EPISODE') !== -1 && txt.length < 400) {
          var st = window.getComputedStyle(el);
          var bg = st.backgroundColor || '';
          // If card has a bright/light background (e.g. beige/cream) while text is light/unreadable
          var m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/i);
          if (m) {
            var lum = 0.299 * parseInt(m[1], 10) + 0.587 * parseInt(m[2], 10) + 0.114 * parseInt(m[3], 10);
            if (lum > 180) {
              el.dataset.hudPodcastFixed = '1';
              el.style.setProperty('background-color', '#1c1f24', 'important');
              el.style.setProperty('color', '#e5e7eb', 'important');
              el.style.setProperty('border-color', '#343841', 'important');
              var kids = el.querySelectorAll('*');
              for (var k = 0; k < kids.length; k++) {
                var kd = kids[k];
                kd.style.setProperty('color', '#e5e7eb', 'important');
                kd.style.setProperty('max-width', '100%', 'important');
              }
            }
          }
        }
      }
    } catch (e) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function(){ setTimeout(hudFixPodcastAndBrokenArt, 350); });
  } else {
    setTimeout(hudFixPodcastAndBrokenArt, 350);
  }
  setTimeout(hudFixPodcastAndBrokenArt, 1200);
  setTimeout(hudFixPodcastAndBrokenArt, 2600);
})();
