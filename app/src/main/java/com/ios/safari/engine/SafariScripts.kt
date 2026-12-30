package com.ios.safari.engine

/**
 * Injected JavaScript payloads powering:
 * - Website theme-color tinting
 * - Cosmetic Ad & Cookie Banner Blocker (EasyList-style CSS)
 * - iOS 27.3 Adaptive Dark Mode (repaints colours; pictures are never filtered)
 * - Reader Mode DOM article extractor
 * - iOS 18-27 Distraction Control element picker
 */
object SafariScripts {

    /**
     * The colour behind the status bar, chosen as Safari on iOS 26 and later chooses it: a header
     * fixed or stuck to the top and spanning most of the width, else the page's own background.
     * The theme-color tag is ignored, as Safari now ignores it. Returns "#rrggbb".
     */
    const val TOP_COLOR_JS = """
        (function() {
            var width = window.innerWidth;
            if (!width) return '';
            var ctx = document.createElement('canvas').getContext('2d', { willReadFrequently: true });
            // Any CSS colour notation, as red, green, blue and opacity
            function rgba(css) {
                ctx.clearRect(0, 0, 1, 1);
                ctx.fillStyle = 'rgba(0,0,0,0)';
                ctx.fillStyle = css;
                ctx.fillRect(0, 0, 1, 1);
                return ctx.getImageData(0, 0, 1, 1).data;
            }
            function over(top, base) {
                var a = top[3] / 255;
                return [0, 1, 2].map(function(i) { return Math.round(top[i] * a + base[i] * (1 - a)); });
            }
            var page = [255, 255, 255];
            [document.documentElement, document.body].forEach(function(e) {
                if (e) page = over(rgba(getComputedStyle(e).backgroundColor), page);
            });
            function stuck(e) {
                for (; e && e !== document.body && e !== document.documentElement; e = e.parentElement) {
                    var p = getComputedStyle(e).position;
                    if (p === 'fixed' || p === 'sticky') return true;
                }
                return false;
            }
            function header() {
                var found = document.elementsFromPoint(width / 2, 2);
                for (var i = 0; i < found.length; i++) {
                    var box = found[i].getBoundingClientRect();
                    if (box.top > 4 || box.height <= 4 || box.width < width * 0.8) continue;
                    var c = rgba(getComputedStyle(found[i]).backgroundColor);
                    // A faint scrim dims the page but is not a header
                    if (c[3] > 25 && stuck(found[i])) return c;
                }
                return null;
            }
            var bar = header();
            var shown = bar ? over(bar, page) : page;
            return '#' + shown.map(function(v) { return (v < 16 ? '0' : '') + v.toString(16); }).join('');
        })();
    """

    /**
     * EasyList-inspired cosmetic CSS to collapse leftover ad slots, sticky banners,
     * sponsored native widgets (Taboola/Outbrain/MGID), and pop-up backdrops.
     */
    fun buildCosmeticAdBlockJs(blockCookieBanners: Boolean): String {
        val cookieSelectors = if (blockCookieBanners) {
            """
            ,#onetrust-consent-sdk,#onetrust-banner-sdk,.onetrust-pc-dark-filter,
            #CybotCookiebotDialog,#CybotCookiebotDialogBodyUnderlay,
            .cc-window,.cc-banner,#cookie-banner,#cookie-notice,.cookie-banner,
            .cookie-consent,#gdpr-banner,.gdpr-banner,[id*="cookie-consent"],
            [class*="cookie-banner"],[id*="consent-banner"],[class*="consent-modal"],
            .fc-consent-root,#qc-cmp2-container,#sp_message_container_
            """.trimIndent().replace("\n", "")
        } else ""

        return """
            (function() {
                var css = 'ins.adsbygoogle,.adsbygoogle,iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"],' +
                          'iframe[id^="google_ads_"],[id^="div-gpt-ad"],[data-ad-slot],[data-google-query-id],' +
                          '.taboola,.trc_rbox_container,#taboola-below-article-thumbnails,.OUTBRAIN,[data-widget-id*="taboola"],' +
                          '.mgid-widget,.rc-widget,.revcontent,.ad-banner,.ad-container,.ad-wrapper,.ad-slot,.ad-box,' +
                          '.banner-ad,.sticky-ad,.floating-ad,.popup-ad,.interstitial-ad,.sponsored-ad,.native-ad,' +
                          '[aria-label="advertisement"],[aria-label="Advertisement"],[data-testid="ad-slot"]$cookieSelectors ' +
                          '{ display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; pointer-events: none !important; }';
                var el = document.getElementById('__safari_cosmetic_adblock');
                if (!el) {
                    el = document.createElement('style');
                    el.id = '__safari_cosmetic_adblock';
                    (document.head || document.documentElement).appendChild(el);
                }
                el.textContent = css;
            })();
        """.trimIndent()
    }

    /**
     * Element hiding from the filter lists, plus a skipper for video ads on YouTube.
     * Each selector gets its own rule so one the browser can't read doesn't lose the rest.
     */
    fun buildFilterListJs(selectors: List<String>): String {
        val list = org.json.JSONArray(selectors).toString()
        return """
            (function() {
                if (window.__safariFilters) {
                    // Blocking was turned off and on again while this page stayed open
                    var kept = document.getElementById('__safari_filter_lists');
                    if (kept) kept.disabled = false;
                    return;
                }
                window.__safariFilters = true;
                var style = document.createElement('style');
                style.id = '__safari_filter_lists';
                (document.head || document.documentElement).appendChild(style);
                var sheet = style.sheet;
                function add(rule) { try { sheet.insertRule(rule, sheet.cssRules.length); } catch (e) {} }
                $list.forEach(function(s) { add(s + '{display:none!important}'); });

                var seen = new Set();
                var pending = false;
                function scan() {
                    pending = false;
                    var names = [];
                    function note(n) { if (!seen.has(n)) { seen.add(n); names.push(n); } }
                    document.querySelectorAll('[id],[class]').forEach(function(el) {
                        if (el.id) note('#' + el.id);
                        if (el.classList) el.classList.forEach(function(c) { note('.' + c); });
                    });
                    if (!names.length || !window.SafariBridge || !window.SafariBridge.hideRulesFor) return;
                    var css = window.SafariBridge.hideRulesFor(names.join(' '));
                    if (css) css.split('}').forEach(function(r) { if (r) add(r + '}'); });
                }
                var youtube = /(^|\.)youtube\.com${'$'}/.test(location.hostname);
                function skipVideoAd() {
                    var player = document.querySelector('.ad-showing');
                    if (!player) return;
                    var video = player.querySelector('video');
                    if (video && isFinite(video.duration)) video.currentTime = video.duration;
                    var skip = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');
                    if (skip) skip.click();
                }
                scan();
                new MutationObserver(function() {
                    if (youtube) skipVideoAd();
                    if (!pending) { pending = true; setTimeout(scan, 600); }
                }).observe(document.documentElement, { childList: true, subtree: true, attributes: youtube });
            })();
        """.trimIndent()
    }

    const val REMOVE_COSMETIC_ADBLOCK_JS = """
        (function() {
            var el = document.getElementById('__safari_cosmetic_adblock');
            if (el) el.remove();
            var lists = document.getElementById('__safari_filter_lists');
            if (lists) lists.disabled = true;
        })();
    """

    /**
     * Adaptive Dark for WebViews too old to darken pages themselves. It repaints the page's own
     * colours (backgrounds, text, borders) and never filters, so pictures keep their real colours.
     */
    const val ENABLE_ADAPTIVE_DARK_MODE_JS = """
        (function() {
            try {
                if (window.__safariDark || !document.body) return;
                var rgb = function(c) {
                    var m = c.match(/[0-9.]+/g);
                    return c.indexOf('rgb') === 0 && m ? { r: +m[0], g: +m[1], b: +m[2], a: m.length > 3 ? +m[3] : 1 } : null;
                };
                var lum = function(c) { return (0.299 * c.r + 0.587 * c.g + 0.114 * c.b) / 255; };
                // Already dark: leave it alone
                var page = rgb(getComputedStyle(document.body).backgroundColor);
                if (!page || page.a < 0.2) page = rgb(getComputedStyle(document.documentElement).backgroundColor);
                if (page && page.a > 0.2 && lum(page) < 0.35) return;
                // The same hue at another lightness
                var shade = function(c, to) {
                    var shift = (to - lum(c)) * 255;
                    var v = function(x) { return Math.round(Math.max(0, Math.min(255, x + shift))); };
                    return 'rgba(' + v(c.r) + ',' + v(c.g) + ',' + v(c.b) + ',' + c.a + ')';
                };
                var changed = [], seen = new WeakSet();
                var paint = function(top) {
                    var list = [top].concat(Array.prototype.slice.call(top.getElementsByTagName('*')));
                    var edits = [];
                    // Read everything first, so a colour passed down to children is not turned twice
                    list.forEach(function(e) {
                        if (seen.has(e) || !e.style || /^(IMG|VIDEO|CANVAS|PICTURE|IFRAME|SCRIPT|STYLE)$/.test(e.tagName)) return;
                        seen.add(e);
                        var s = getComputedStyle(e), set = [];
                        var back = rgb(s.backgroundColor), text = rgb(s.color), line = rgb(s.borderTopColor);
                        if (back && back.a > 0 && lum(back) > 0.5) set.push(['background-color', shade(back, 0.07 + (1 - lum(back)) * 0.5)]);
                        if (text && lum(text) < 0.55) set.push(['color', shade(text, 0.9 - lum(text) * 0.5)]);
                        if (line && line.a > 0 && lum(line) > 0.5 && parseFloat(s.borderTopWidth) > 0) set.push(['border-color', shade(line, 0.24)]);
                        if (set.length) edits.push([e, set]);
                    });
                    edits.forEach(function(edit) {
                        changed.push([edit[0], edit[0].getAttribute('style')]);
                        edit[1].forEach(function(p) { edit[0].style.setProperty(p[0], p[1], 'important'); });
                    });
                };
                var style = document.createElement('style');
                style.id = '__safari_adaptive_dark';
                style.textContent = ':root { color-scheme: dark; background-color: #121214; color: #e5e5e7; }';
                paint(document.documentElement);
                (document.head || document.documentElement).appendChild(style);
                var watcher = new MutationObserver(function(records) {
                    records.forEach(function(r) {
                        r.addedNodes.forEach(function(n) { if (n.nodeType === 1) paint(n); });
                    });
                });
                watcher.observe(document.body, { childList: true, subtree: true });
                window.__safariDark = { changed: changed, watcher: watcher };
            } catch (e) {}
        })();
    """

    /** Puts back whatever either darkening script changed. */
    const val DISABLE_ADAPTIVE_DARK_MODE_JS = """
        (function() {
            var dark = window.__safariDark;
            if (dark) {
                dark.watcher.disconnect();
                dark.changed.forEach(function(c) {
                    if (c[1] === null) c[0].removeAttribute('style'); else c[0].setAttribute('style', c[1]);
                });
                delete window.__safariDark;
            }
            var meta = document.querySelector('meta[data-safari-scheme]');
            if (meta) {
                meta.content = meta.getAttribute('data-safari-scheme');
                meta.removeAttribute('data-safari-scheme');
            }
            var style = document.getElementById('__safari_adaptive_dark');
            if (!style) return;
            style.remove();
            var root = document.documentElement, shown = root.style.display, x = window.scrollX, y = window.scrollY;
            root.style.display = 'none';
            void root.offsetHeight;
            root.style.display = shown;
            window.scrollTo(x, y);
        })();
    """

    /**
     * For when the engine does the darkening: it leaves alone any page that says it has its own dark
     * style or is light only. One of those that still shows light is told to count as a plain light
     * page, so the engine darkens it like any other and pictures stay as they are.
     */
    val DARKEN_IF_LEFT_LIGHT_JS = """
        (function() {
            var root = document.documentElement;
            if (!root || !document.body || document.getElementById('__safari_adaptive_dark')) return;
            var meta = document.querySelector('meta[name="color-scheme"]');
            var says = (meta ? meta.content : '') + ' ' + getComputedStyle(root).colorScheme;
            if (!/dark|only/.test(says)) return;
            // What is painted in the middle of the screen; nothing painted at all means white
            var e = document.elementFromPoint(window.innerWidth / 2, window.innerHeight / 2);
            // Past the end of a short page the body's colour still paints the screen
            if (!e || e === root) e = document.body;
            var light = true;
            for (; e; e = e.parentElement) {
                var m = getComputedStyle(e).backgroundColor.match(/[0-9.]+/g);
                if (m && (m.length < 4 || +m[3] > 0.5)) {
                    light = (0.299 * m[0] + 0.587 * m[1] + 0.114 * m[2]) / 255 > 0.6;
                    break;
                }
            }
            if (!light) return;
            if (meta) {
                meta.setAttribute('data-safari-scheme', meta.content);
                meta.content = 'light';
            }
            var style = document.createElement('style');
            style.id = '__safari_adaptive_dark';
            style.textContent = ':root { color-scheme: light !important; }';
            (document.head || root).appendChild(style);
            // The page behind everything is only repainted when the layout is rebuilt
            var shown = root.style.display, x = window.scrollX, y = window.scrollY;
            root.style.display = 'none';
            void root.offsetHeight;
            root.style.display = shown;
            window.scrollTo(x, y);
        })();
    """

    const val EXTRACT_READER_ARTICLE_JS = """
        (function() {
            try {
                function cleanText(el) {
                    return (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                }
                var title = '';
                var ogTitle = document.querySelector('meta[property="og:title"]');
                var h1 = document.querySelector('article h1, main h1, h1');
                if (h1 && cleanText(h1).length > 3) title = cleanText(h1);
                else if (ogTitle && ogTitle.content) title = ogTitle.content;
                else title = document.title || '';

                var byline = '';
                var authorMeta = document.querySelector('meta[name="author"], [rel="author"], .author, .byline');
                if (authorMeta) byline = authorMeta.content || cleanText(authorMeta);
                if (byline.length > 80) byline = byline.slice(0, 80);

                var siteMeta = document.querySelector('meta[property="og:site_name"]');
                var siteName = (siteMeta && siteMeta.content) ? siteMeta.content : location.hostname.replace(/^www\./, '');

                var heroMeta = document.querySelector('meta[property="og:image"]');
                var heroImage = (heroMeta && heroMeta.content) ? heroMeta.content : '';

                var root = document.querySelector('article') ||
                           document.querySelector('[role="main"]') ||
                           document.querySelector('main') ||
                           document.body;

                var candidates = root.querySelectorAll('h2, h3, p, blockquote, pre, li, img');
                var blocks = [];
                var wordCount = 0;
                var seenText = {};

                for (var i = 0; i < candidates.length && blocks.length < 180; i++) {
                    var el = candidates[i];
                    if (el.closest('nav, header, footer, aside, form, script, style, .nav, .menu, .sidebar, .comments, .cookie, .ad')) continue;
                    var tag = el.tagName.toLowerCase();
                    if (tag === 'img') {
                        var src = el.currentSrc || el.src || '';
                        if (src && (el.naturalWidth === 0 || el.naturalWidth > 220) && src !== heroImage && /^https?:/.test(src)) {
                            blocks.push({ type: 'img', src: src, text: el.alt || '' });
                        }
                        continue;
                    }
                    var t = cleanText(el);
                    // Short lines are menu text on a bare page, but part of the story inside an article
                    if (tag === 'p' && t.length < 28 && root === document.body) continue;
                    if (tag === 'li' && t.length < 12) continue;
                    if (t.length < 4 || seenText[t]) continue;
                    seenText[t] = true;
                    wordCount += t.split(' ').length;
                    var mapped = tag === 'pre' ? 'code' : tag;
                    blocks.push({ type: mapped, text: t, src: '' });
                }

                if (blocks.length === 0) {
                    var rawParas = (document.body.innerText || '').split(/\n{2,}/);
                    for (var j = 0; j < rawParas.length && blocks.length < 60; j++) {
                        var p = rawParas[j].replace(/\s+/g, ' ').trim();
                        if (p.length > 35) {
                            wordCount += p.split(' ').length;
                            blocks.push({ type: 'p', text: p, src: '' });
                        }
                    }
                }

                var minutes = Math.max(1, Math.round(wordCount / 220));
                return JSON.stringify({
                    title: title,
                    byline: byline,
                    siteName: siteName,
                    heroImage: heroImage,
                    readMinutes: minutes,
                    blocks: blocks
                });
            } catch (e) {
                return '';
            }
        })();
    """

    /** Takes the place of the engine's own error page. The link loads the address again. */
    fun buildErrorPageJs(url: String): String = """
        (function(url) {
            var dark = window.matchMedia('(prefers-color-scheme: dark)').matches;
            var root = document.documentElement;
            root.innerHTML = '<head><meta name="viewport" content="width=device-width,initial-scale=1"></head><body></body>';
            var body = root.querySelector('body');
            body.style.cssText = 'margin:0;height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding:0 32px;box-sizing:border-box;font-family:sans-serif;background:' + (dark ? '#000;color:#fff' : '#fff;color:#000');
            function add(tag, text, css) { var e = document.createElement(tag); e.textContent = text; e.style.cssText = css; body.appendChild(e); return e; }
            add('h1', 'Safari Can\u2019t Open the Page', 'font-size:22px;margin:0 0 10px');
            add('p', navigator.onLine ? 'The server can\u2019t be reached.' : 'Your phone isn\u2019t connected to the internet.', 'font-size:15px;opacity:.6;margin:0 0 22px');
            add('a', 'Try Again', 'font-size:17px;color:#007aff;text-decoration:none;padding:10px 24px;border-radius:22px;background:rgba(127,127,127,.16)').href = url;
        })(${org.json.JSONObject.quote(url)});
    """.trimIndent()

    fun buildApplyHiddenSelectorsJs(selectors: List<String>): String {
        if (selectors.isEmpty()) return ""
        val escaped = selectors.joinToString(",") {
            it.replace("\\", "\\\\").replace("'", "\\'")
        }
        return """
            (function() {
                var css = '$escaped { display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }';
                var existing = document.getElementById('__safari_distraction_style');
                if (!existing) {
                    existing = document.createElement('style');
                    existing.id = '__safari_distraction_style';
                    document.head.appendChild(existing);
                }
                existing.textContent = css;
            })();
        """.trimIndent()
    }

    const val ENABLE_DISTRACTION_CONTROL_JS = """
        (function() {
            if (window.__safariDistractionActive) return;
            window.__safariDistractionActive = true;
            var overlay = document.createElement('div');
            overlay.id = '__safari_dc_overlay';
            overlay.style.cssText = 'position:fixed;z-index:2147483647;pointer-events:none;border:2.5px solid #007AFF;background:rgba(0,122,255,0.16);border-radius:14px;transition:all 0.14s ease;display:none;box-shadow:0 0 0 4px rgba(0,122,255,0.12);';
            document.documentElement.appendChild(overlay);

            function cssPath(el) {
                if (!el || el.nodeType !== 1) return '';
                if (el.id && !/\d{4,}/.test(el.id)) return '#' + CSS.escape(el.id);
                var parts = [];
                var cur = el;
                while (cur && cur.nodeType === 1 && cur !== document.body && parts.length < 4) {
                    var seg = cur.tagName.toLowerCase();
                    if (cur.className && typeof cur.className === 'string') {
                        var cls = cur.className.trim().split(/\s+/).filter(function(c){ return c && c.length < 28 && !/^__safari/.test(c); }).slice(0,2);
                        if (cls.length) seg += '.' + cls.map(function(c){ return CSS.escape(c); }).join('.');
                    }
                    parts.unshift(seg);
                    cur = cur.parentElement;
                }
                return parts.join(' > ');
            }

            window.__safariDcHandler = function(e) {
                if (!window.__safariDistractionActive) return;
                e.preventDefault();
                e.stopPropagation();
                var el = document.elementFromPoint(e.clientX, e.clientY);
                if (!el || el === document.body || el === document.documentElement || el.id === '__safari_dc_overlay') return;
                var rect = el.getBoundingClientRect();
                overlay.style.display = 'block';
                overlay.style.left = rect.left + 'px';
                overlay.style.top = rect.top + 'px';
                overlay.style.width = rect.width + 'px';
                overlay.style.height = rect.height + 'px';
                window.__safariSelectedDcEl = el;
                var sel = cssPath(el);
                if (window.SafariBridge && window.SafariBridge.onDistractionSelected) {
                    window.SafariBridge.onDistractionSelected(sel);
                }
            };
            document.addEventListener('click', window.__safariDcHandler, true);
        })();
    """

    const val HIDE_SELECTED_DISTRACTION_JS = """
        (function() {
            var el = window.__safariSelectedDcEl;
            var ov = document.getElementById('__safari_dc_overlay');
            if (ov) ov.style.display = 'none';
            if (el) {
                el.style.transition = 'transform 0.34s cubic-bezier(.4,0,.2,1), opacity 0.34s ease, filter 0.34s ease';
                el.style.opacity = '0';
                el.style.transform = 'scale(0.86)';
                el.style.filter = 'blur(10px)';
                setTimeout(function() { el.style.display = 'none'; }, 350);
                window.__safariSelectedDcEl = null;
            }
        })();
    """

    const val DISABLE_DISTRACTION_CONTROL_JS = """
        (function() {
            window.__safariDistractionActive = false;
            window.__safariSelectedDcEl = null;
            var ov = document.getElementById('__safari_dc_overlay');
            if (ov) ov.remove();
            if (window.__safariDcHandler) {
                document.removeEventListener('click', window.__safariDcHandler, true);
            }
        })();
    """

    const val CLEAR_HIDDEN_DISTRACTIONS_JS = """
        (function() {
            var st = document.getElementById('__safari_distraction_style');
            if (st) st.remove();
        })();
    """
}
