// Web Browser v102.0 — On-Demand Tools (Pickers, Reader, TTS, Inspector, Home RSS)
(function() {
  if (window.__hudToolsLoaded) return;
  window.__hudToolsLoaded = true;
  const __core = window.__hudCore || {};
  const host = __core.host || (location.hostname || '').replace(/^www\./, '').toLowerCase();
  const isInternal = Boolean(__core.isInternal || location.protocol === 'file:');
  const isHudOwnEl = __core.isHudOwnEl || function(el) {
    if (!el || el.nodeType !== 1) return false;
    if (el.id && el.id.startsWith('__hud_')) return true;
    return Boolean(el.closest && el.closest('[id^="__hud_"]'));
  };
  const applyBlockedSelectors = __core.applyBlockedSelectors || window.__hudApplySelectors || function() {};
  const applyDarkRules = __core.applyDarkRules || window.__hudApplyDarkRules || function() {};
  const VIDEO_NOISE_RE = __core.VIDEO_NOISE_RE || /(doubleclick\.net|googlesyndication\.com|googleadservices\.com|\bvast\b|\bvmap\b|pixel|beacon)/i;
  const __hudDetectedVideoUrls = __core.__hudDetectedVideoUrls || new Set();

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
    window.__hudPickerActive = false;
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



  window.__hudStartPicker = function() {
    if (isInternal) return;
    if (pickerActive) { window.__hudStopPicker(); return; }
    pickerActive = true;
    window.__hudPickerActive = true;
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


  // On-demand Page Color Picker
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

})();
