/*
 * Ads on social sites come from the same address as the posts, so filter lists can't block them.
 * This runs before the site's own scripts. It takes promoted entries out of the data the site
 * loads, and hides any that reach the page another way.
 */
(function () {
    'use strict';
    if (window.__safariSocialShield) return;
    window.__safariSocialShield = true;

    var host = location.hostname;
    function on(domain) { return host === domain || host.slice(-domain.length - 1) === '.' + domain; }

    var site = on('x.com') || on('twitter.com') ? 'x'
        : on('reddit.com') ? 'reddit'
        : on('facebook.com') ? 'facebook'
        : on('instagram.com') ? 'instagram'
        : on('threads.com') || on('threads.net') ? 'threads'
        : on('linkedin.com') ? 'linkedin'
        : on('tiktok.com') ? 'tiktok'
        : on('pinterest.com') ? 'pinterest'
        : null;
    if (!site) return;

    // ---- Data: which entries of a list are ads -------------------------------------------

    function xPromoted(e) {
        if (!e) return false;
        if (typeof e.entryId === 'string' && /^promoted/i.test(e.entryId)) return true;
        var c = e.content, i = e.item;
        return !!((c && c.itemContent && c.itemContent.promotedMetadata) ||
            (i && i.itemContent && i.itemContent.promotedMetadata) ||
            (e.itemContent && e.itemContent.promotedMetadata) ||
            e.promotedMetadata || e.promoted_metadata);
    }

    var isAd = {
        x: xPromoted,
        reddit: function (e) {
            var n = e && (e.node || e.data || e);
            return !!n && (n.__typename === 'AdPost' || !!n.adPayload || n.promoted === true || n.isSponsored === true);
        },
        facebook: function (e) {
            var n = e && (e.node || e);
            return !!n && (!!n.sponsored_data || n.category === 'SPONSORED');
        },
        instagram: function (e) {
            var n = e && (e.node || e);
            if (!n) return false;
            var m = n.media_or_ad || n.media || n;
            return !!(n.ad || n.is_ad || m.ad_id || m.dr_ad_type || m.product_type === 'ad');
        },
        threads: function (e) {
            var n = e && (e.node || e);
            var items = n && (n.thread_items || (n.text_post_app_thread && n.text_post_app_thread.thread_items));
            return !!n && (!!n.ad || n.is_ad === true || (Array.isArray(items) && items.some(function (t) {
                return t && t.post && (t.post.ad_id || t.post.is_ad);
            })));
        },
        tiktok: function (e) {
            var n = e && (e.item || e);
            return !!n && (n.isAd === true || n.is_ads === true);
        },
        pinterest: function (e) {
            var n = e && (e.node || e);
            return !!n && (n.is_promoted === true || n.isPromoted === true || n.is_third_party_ad === true);
        },
        linkedin: null // LinkedIn renders its feed on the server
    }[site];

    function prune(value, depth) {
        if (!value || typeof value !== 'object' || depth > 40) return value;
        if (Array.isArray(value)) {
            // Shift kept entries down in place, so anything holding this array sees the change
            var kept = 0;
            for (var i = 0; i < value.length; i++) {
                var entry = value[i];
                if (entry && typeof entry === 'object') {
                    if (isAd(entry)) continue;
                    prune(entry, depth + 1);
                }
                value[kept++] = entry;
            }
            if (kept !== value.length) value.length = kept;
        } else {
            for (var key in value) {
                var child = value[key];
                if (child && typeof child === 'object') prune(child, depth + 1);
            }
        }
        return value;
    }

    function clean(data) {
        // A shape we don't expect must never break the site
        try { return prune(data, 0); } catch (e) { return data; }
    }

    if (isAd) {
        var parse = JSON.parse;
        JSON.parse = function () { return clean(parse.apply(this, arguments)); };

        if (window.Response) {
            var json = Response.prototype.json;
            Response.prototype.json = function () { return json.apply(this, arguments).then(clean); };
        }

        var response = window.XMLHttpRequest &&
            Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, 'response');
        if (response && response.get) {
            var cleaned = new WeakSet();
            Object.defineProperty(XMLHttpRequest.prototype, 'response', {
                configurable: true,
                enumerable: response.enumerable,
                get: function () {
                    var data = response.get.call(this);
                    if (this.responseType === 'json' && data && !cleaned.has(data)) {
                        cleaned.add(data);
                        clean(data);
                    }
                    return data;
                }
            });
        }
    }

    // ---- Page: hide ads that are already in the HTML -------------------------------------

    var selectors = {
        x: [
            '[data-testid="cellInnerDiv"]:has([data-testid="placementTracking"] [data-testid$="-impression-pixel"])',
            '[data-testid="cellInnerDiv"]:has(a[href*="src=promoted_trend_click"])'
        ],
        reddit: [
            'shreddit-ad-post', 'shreddit-comments-page-ad', 'shreddit-comment-tree-ad', 'shreddit-sidebar-ad',
            'article:has(> shreddit-ad-post)', 'article:has(> shreddit-ad-post) + hr', '.promotedlink',
            '[data-faceplate-tracking-context*="\\"promoted\\":true"]'
        ],
        facebook: ['[data-pagelet="RightRail"] a[href*="/ads/"]'],
        instagram: ['article:has(a[href^="https://www.facebook.com/ads/"])'],
        threads: [],
        linkedin: [
            '[data-is-sponsored]', '[data-sponsored-tracking-url]', '[componentkey*="urn:li:sponsoredContent"]',
            '.ad-banner-container'
        ],
        tiktok: ['[class*="ArticleItemContainer"]:has([data-e2e="ad-tag"])', '[class*="DivItemContainer"]:has([data-e2e="ad-tag"])'],
        pinterest: ['[data-grid-item="true"]:has([data-test-id="pinrep-footer"] a[rel~="nofollow"])']
    }[site].concat('[data-safari-ad]');

    // One rule each, so a selector the browser can't read doesn't lose the rest.
    // A constructed sheet leaves the page's own HTML untouched.
    try {
        var sheet = new CSSStyleSheet();
        selectors.forEach(function (s) {
            try { sheet.insertRule(s + '{display:none!important}', sheet.cssRules.length); } catch (e) {}
        });
        document.adoptedStyleSheets = Array.prototype.concat.call(document.adoptedStyleSheets, sheet);
        // A site that sets its own list would drop ours
        document.addEventListener('DOMContentLoaded', function () {
            if (Array.prototype.indexOf.call(document.adoptedStyleSheets, sheet) < 0) {
                document.adoptedStyleSheets = Array.prototype.concat.call(document.adoptedStyleSheets, sheet);
            }
        });
    } catch (e) {}

    // ---- Page: posts that are only marked by a word ---------------------------------------

    var labelled = {
        x: { post: 'article', label: /^(Ad|Promoted)$/ },
        facebook: { post: '[data-tracking-duration-id], [aria-posinset], article', label: /^Sponsored( ?[·•].*)?$/ },
        instagram: { post: 'article', label: /^(Sponsored|Ad)$/ },
        linkedin: { post: 'li, article, [data-urn]', label: /^(Promoted|Sponsored)( by .{1,60})?$/ }
    }[site];
    if (!labelled) return;

    // The marker sits in a post's header, so only its first few pieces of text count.
    // Anything further down is what someone wrote.
    var HEADER_TEXTS = 10;

    function markedAsAd(post) {
        var walker = document.createTreeWalker(post, NodeFilter.SHOW_TEXT);
        var seen = 0, node;
        while (seen < HEADER_TEXTS && (node = walker.nextNode())) {
            var text = node.nodeValue.trim();
            if (!text) continue;
            seen++;
            if (labelled.label.test(text) && !node.parentElement.closest('[data-testid="tweetText"]')) return true;
        }
        return false;
    }

    function scan() {
        pending = false;
        var posts = document.querySelectorAll(labelled.post);
        for (var i = 0; i < posts.length; i++) {
            var post = posts[i];
            // Lists reuse their rows, so a row can stop being an ad
            var ad = markedAsAd(post);
            if (ad !== post.hasAttribute('data-safari-ad')) post.toggleAttribute('data-safari-ad', ad);
        }
    }

    var pending = false;
    new MutationObserver(function () {
        if (!pending) { pending = true; setTimeout(scan, 300); }
    }).observe(document, { childList: true, subtree: true, characterData: true });
})();
