// Web Browser v102.0 — On-Demand In-Place & Selection Translate Engine
(function() {
  if (window.__hudTranslateModuleLoaded) return;
  window.__hudTranslateModuleLoaded = true;
  const __core = window.__hudCore || {};
  const host = __core.host || (location.hostname || '').replace(/^www\./, '').toLowerCase();
  const isInternal = Boolean(__core.isInternal || location.protocol === 'file:');
  const cfg = __core.cfg || {};
  const getConfig = __core.getConfig || function() { return cfg; };
  const __hudShadowRoots = __core.__hudShadowRoots || new Set();
  const isHudOwnEl = __core.isHudOwnEl || function(el) {
    if (!el || el.nodeType !== 1) return false;
    if (el.id && el.id.startsWith('__hud_')) return true;
    return Boolean(el.closest && el.closest('[id^="__hud_"]'));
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

})();
