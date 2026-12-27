package com.ios.safari.engine

/** Finds out whether a page is laid out like an app, with its own bar along the bottom. */
object BottomBarScripts {
    /**
     * Finds bars fixed or sticky on the bottom edge (at least half the page wide, not most of its
     * height) and lifts them by [dp], gliding as Safari's toolbar does. Answers with the bar's
     * colour, for the strip beneath it, or nothing when the page has no such bar. Moving the site's bar this way means the web view itself is never resized.
     * [viewWidthDp] converts dp to the page's own pixels, which differ on zoomed-out pages.
     */
    fun liftBars(dp: Float, viewWidthDp: Int): String = """
        (function(){
          var w = window.innerWidth, h = window.innerHeight;
          var lifted = (window.__safariBars || []).filter(function(e){ return e.isConnected; });
          var xs = [0.1, 0.5, 0.9], ys = [h - 4, h - 28];
          for (var i = 0; i < xs.length; i++) for (var j = 0; j < ys.length; j++) {
            var e = document.elementFromPoint(w * xs[i], ys[j]), bar = null;
            while (e && e !== document.body && e !== document.documentElement) {
              var p = getComputedStyle(e).position;
              if (p === 'fixed' || p === 'sticky') bar = e;
              e = e.parentElement || (e.getRootNode && e.getRootNode().host) || null;
            }
            if (!bar || lifted.some(function(o){ return o === bar || o.contains(bar) || bar.contains(o); })) continue;
            var r = bar.getBoundingClientRect();
            if (r.bottom >= h - 2 && r.height >= 24 && r.height <= h * 0.6 && r.width >= w * 0.5) lifted.push(bar);
          }
          window.__safariBars = lifted;
          var px = Math.round($dp * w / $viewWidthDp);
          lifted.forEach(function(e){
            if (!e.__safariEased) {
              e.__safariEased = true;
              e.style.setProperty('transition', 'translate .35s cubic-bezier(.32,.72,0,1)', 'important');
              e.getBoundingClientRect();
            }
            e.style.setProperty('translate', '0 ' + (-px) + 'px', 'important');
          });
          if (!lifted.length) return '';
          function solid(e){
            var c = e && getComputedStyle(e).backgroundColor, n = c && c.match(/[\d.]+/g);
            return n && (n.length < 4 || +n[3] >= 0.5) ? c : '';
          }
          var queue = [lifted[0]], color = '';
          for (var k = 0; k < queue.length && k < 40 && !color; k++) {
            color = solid(queue[k]);
            queue.push.apply(queue, queue[k].children);
          }
          return color || solid(document.body) || solid(document.documentElement) || 'rgb(255, 255, 255)';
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
