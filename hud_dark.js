// Web Browser v102.0 — On-Demand Custom JS Force Dark Engine
(function() {
  if (window.__hudDarkModuleLoaded) return;
  window.__hudDarkModuleLoaded = true;
  const __core = window.__hudCore || {};
  const host = __core.host || (location.hostname || '').replace(/^www\./, '').toLowerCase();
  const isInternal = Boolean(__core.isInternal || location.protocol === 'file:');
  const isSubFrame = Boolean(__core.isSubFrame);
  const cfg = __core.cfg || {};
  const __hudShadowRoots = __core.__hudShadowRoots || new Set();
  const activeHudDarkRules = __core.activeHudDarkRules || [];
  const applyDarkRules = __core.applyDarkRules || window.__hudApplyDarkRules || function() {};
  const hudBlockEmbeds = Boolean(__core.hudBlockEmbeds);
  const sweepBlockedEmbeds = __core.sweepBlockedEmbeds || function() {};
  const startEmbedObserver = __core.startEmbedObserver || function() {};
  const ensureStylusAtEndOfDom = __core.ensureStylusAtEndOfDom || function() {};
  const getHudHasActiveStylus = __core.getHudHasActiveStylus || function() { return false; };
  let hudHasActiveStylus = getHudHasActiveStylus();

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
    if (window.__hudCore) window.__hudCore.hudDarkBgStyle = hudDarkBgStyle;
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
    if (getHudHasActiveStylus()) {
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
    if (getHudHasActiveStylus()) {
      ensureStylusAtEndOfDom();
    }
    if (hudBlockEmbeds && document.body) {
      sweepBlockedEmbeds(document.body);
      startEmbedObserver();
    }
    if (!hudDarkDesired || isInternal) {
      if (!getHudHasActiveStylus() || document.readyState !== 'loading') {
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
  const shouldForceDarkHere = ((!getHudHasActiveStylus() && cfg.forceDark) || (isSubFrame && !isVideoHost && cfg.darkenSocialEmbeds !== false)) && !isInternal;

  window.addEventListener('pageshow', function(ev) {
    try {
      if (ev && ev.persisted) {
        removePreDarkShield();
        if (getHudHasActiveStylus()) ensureStylusAtEndOfDom();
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
  } else if (!getHudHasActiveStylus()) {
    removePreDarkShield();
    notifyNativeDarkReady(false);
  }

})();
