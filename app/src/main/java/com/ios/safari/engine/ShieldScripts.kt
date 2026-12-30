package com.ios.safari.engine

/** What filter lists can't do by blocking addresses. */
object ShieldScripts {
    /**
     * YouTube serves its ads from the same addresses as its videos. This removes the ad
     * entries from the player's data before the player reads them, and skips any that slip by.
     */
    const val YOUTUBE_JS = """
    (function() {
        if (window.__safariShield) return;
        window.__safariShield = true;
        var keys = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams'];
        function prune(o) {
            if (o && typeof o === 'object') {
                keys.forEach(function(k) { if (k in o) delete o[k]; });
                if (o.playerResponse) prune(o.playerResponse);
            }
            return o;
        }
        var parse = JSON.parse;
        JSON.parse = function() { return prune(parse.apply(this, arguments)); };
        var json = Response.prototype.json;
        Response.prototype.json = function() { return json.apply(this, arguments).then(prune); };
        var initial;
        try {
            Object.defineProperty(window, 'ytInitialPlayerResponse', {
                configurable: true,
                get: function() { return initial; },
                set: function(v) { initial = prune(v); }
            });
        } catch (e) {}
        setInterval(function() {
            var skip = document.querySelector('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button');
            if (skip) skip.click();
            var video = document.querySelector('.ad-showing video');
            if (video && isFinite(video.duration)) video.currentTime = video.duration;
        }, 500);
    })();
    """

    /**
     * Sites whose ads arrive alongside the posts. assets/social_shield.js runs on these,
     * unless the person turned the shield off for that site.
     */
    val SOCIAL_SITES = listOf(
        "reddit.com", "x.com", "twitter.com", "facebook.com", "instagram.com",
        "threads.com", "threads.net", "linkedin.com", "tiktok.com", "pinterest.com"
    )

    /** Which pages get the social ad script, in the form WebView matches them. */
    fun socialOrigins(isAllowlisted: (String) -> Boolean): Set<String> =
        SOCIAL_SITES.filterNot(isAllowlisted).flatMap { listOf("https://$it", "https://*.$it") }.toSet()

    /** assets/spotify_shield.js runs here, unless the person turned the shield off for Spotify. */
    val SPOTIFY_ORIGINS = setOf("https://open.spotify.com")

    private val trackingParameters = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid",
        "igshid", "mc_eid", "mkt_tok", "_hsenc", "_hsmi", "oly_enc_id", "oly_anon_id", "vero_id"
    )

    /** The address without the parts that only follow people around, as Brave strips them. */
    fun clean(url: String): String {
        val hashAt = url.indexOf('#')
        val hash = if (hashAt < 0) "" else url.substring(hashAt)
        val main = if (hashAt < 0) url else url.substring(0, hashAt)
        val queryAt = main.indexOf('?')
        if (queryAt < 0) return url
        val parts = main.substring(queryAt + 1).split('&')
        val kept = parts.filterNot {
            val name = it.substringBefore('=').lowercase()
            name.startsWith("utm_") || name in trackingParameters
        }
        if (kept.size == parts.size) return url
        return main.substring(0, queryAt) + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + hash
    }
}

/** Run before a page's own scripts for the privacy switches under Advanced. */
val ShieldScripts.GPC_JS: String
    get() = "try{Object.defineProperty(Navigator.prototype,'globalPrivacyControl',{get:function(){return true},configurable:true})}catch(e){}\n"

/** Gives every phone the same hardware answers, and unsettles the canvas read a page fingerprints with. */
val ShieldScripts.FINGERPRINT_JS: String
    get() = """
(function(){
  try {
    var same = function(o, name, value) {
      if (o && name in o) Object.defineProperty(o, name, { get: function() { return value; }, configurable: true });
    };
    same(Navigator.prototype, 'hardwareConcurrency', 4);
    same(Navigator.prototype, 'deviceMemory', 4);
    var seed = (Math.random() * 256) | 0;
    var shake = function(data) {
      for (var i = seed * 4; i < data.length; i += 4 * 509) data[i] = data[i] ^ 1;
    };
    var read = CanvasRenderingContext2D.prototype.getImageData;
    CanvasRenderingContext2D.prototype.getImageData = function() {
      var picture = read.apply(this, arguments);
      shake(picture.data);
      return picture;
    };
    var export_ = HTMLCanvasElement.prototype.toDataURL;
    HTMLCanvasElement.prototype.toDataURL = function() {
      if (!this.width || !this.height || this.width * this.height > 1000000) return export_.apply(this, arguments);
      var copy = document.createElement('canvas');
      copy.width = this.width;
      copy.height = this.height;
      var pen = copy.getContext('2d');
      pen.drawImage(this, 0, 0);
      var picture = read.call(pen, 0, 0, copy.width, copy.height);
      shake(picture.data);
      pen.putImageData(picture, 0, 0);
      return export_.apply(copy, arguments);
    };
    [window.WebGLRenderingContext, window.WebGL2RenderingContext].forEach(function(gl) {
      if (!gl) return;
      var ask = gl.prototype.getParameter;
      gl.prototype.getParameter = function(p) {
        if (p === 37445) return 'WebKit';
        if (p === 37446) return 'WebKit WebGL';
        return ask.apply(this, arguments);
      };
    });
  } catch (e) {}
})();
"""
