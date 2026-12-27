package com.ios.safari.engine

/** Finds out whether a page is laid out like an app, with its own bar along the bottom. */
object BottomBarScripts {
    /**
     * "true" when something fixed or sticky, at least half as wide as the page and not most of its
     * height, sits on the bottom edge. Cookie banners count too: they must stay tappable.
     */
    val DETECT = """
        (function(){
          var w = window.innerWidth, h = window.innerHeight;
          var xs = [0.1, 0.5, 0.9], ys = [h - 4, h - 28];
          for (var i = 0; i < xs.length; i++) for (var j = 0; j < ys.length; j++) {
            var e = document.elementFromPoint(w * xs[i], ys[j]);
            while (e && e !== document.body && e !== document.documentElement) {
              var p = getComputedStyle(e).position;
              if (p === 'fixed' || p === 'sticky') {
                var r = e.getBoundingClientRect();
                if (r.bottom >= h - 2 && r.height >= 24 && r.height <= h * 0.6 && r.width >= w * 0.5) return true;
              }
              e = e.parentElement || (e.getRootNode && e.getRootNode().host) || null;
            }
          }
          return false;
        })()
    """.trimIndent()

    /**
     * Lets the end of a full-screen page scroll up clear of the bars. [share] is the part of the
     * view's height that the bars cover; zero takes the space away again.
     */
    fun endSpace(share: Float): String = """
        (function(){
          var id = '__safari_end_space', s = document.getElementById(id);
          var px = Math.round(window.innerHeight * $share);
          if (!px) { if (s) s.remove(); return; }
          if (!s) { s = document.createElement('style'); s.id = id; (document.head || document.documentElement).appendChild(s); }
          s.textContent = 'body::after{content:"";display:block;clear:both;height:' + px + 'px}';
        })()
    """.trimIndent()
}
