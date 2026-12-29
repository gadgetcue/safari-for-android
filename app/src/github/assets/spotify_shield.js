/*
 * Spotify streams its ads through the same player and addresses as the music, so filter lists
 * can't block them. This runs before the player's own scripts: while an advert is on, it is
 * silenced and run to its end, then the sound and speed are put back.
 */
(function () {
    'use strict';
    if (window.__safariSpotifyShield) return;
    window.__safariSpotifyShield = true;

    // Only the now playing bar's own marks: adverts elsewhere on the page must not mute a song
    var AD_MARKS = '[data-testid="context-item-info-ad-title"], [data-testid="context-item-info-ad-subtitle"], ' +
        '[data-testid="now-playing-bar"] [data-testid="ad-link"]';
    var AD_NAME = /^(advertisement|spotify ad|sponsored)\b/i;
    var LONGEST_SKIPPED = 65; // seconds; anything longer is never jumped over, in case it is a song

    function adPlaying() {
        if (document.querySelector(AD_MARKS)) return true;
        var widget = document.querySelector('[data-testid="now-playing-widget"]');
        if (widget && /advertisement/i.test(widget.getAttribute('aria-label') || '')) return true;
        var meta = navigator.mediaSession && navigator.mediaSession.metadata;
        if (meta && AD_NAME.test(meta.title || '') && !meta.album) return true;
        return /^advertisement\b/i.test(document.title);
    }

    var players = [];     // the player's audio and video, which it never puts in the page
    var held = new Map(); // what each silenced one was set to before
    var timer = null;

    function restore(media) {
        var was = held.get(media);
        if (!was) return;
        held.delete(media);
        media.muted = was.muted;
        media.playbackRate = was.rate;
    }

    function check() {
        var ad = adPlaying();
        players.forEach(function (media) {
            if (!ad) return restore(media);
            if (media.paused || Date.now() < (media.__safariWait || 0)) return;
            if (!held.has(media)) held.set(media, { muted: media.muted, rate: media.playbackRate });
            if (!media.muted) media.muted = true;
            try {
                if (media.playbackRate !== 16) media.playbackRate = 16;
                var length = media.duration;
                if (isFinite(length) && length > 0 && length <= LONGEST_SKIPPED && media.currentTime < length - 0.5) {
                    media.currentTime = length - 0.3;
                }
            } catch (e) { /* the player may refuse; the advert stays silent */ }
        });
    }

    function watch(media) {
        if (players.indexOf(media) >= 0) return;
        players.push(media);
        ['playing', 'durationchange', 'timeupdate'].forEach(function (name) { media.addEventListener(name, check); });
        // The next thing has started loading: give it its sound back before the bar has caught up
        media.addEventListener('loadstart', function () {
            restore(media);
            media.__safariWait = Date.now() + 500;
        });
    }

    var play = HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play = function () {
        watch(this);
        if (!timer) timer = setInterval(check, 300);
        check();
        return play.apply(this, arguments);
    };

    // Picture adverts around the player
    var style = document.createElement('style');
    style.textContent = '[data-testid="ad-slot-container"], [data-testid="home-ads-container"], ' +
        '[data-testid="ads-video-player-npv"], .Root__ads-container { display: none !important; }';
    (function add() {
        var root = document.head || document.documentElement;
        if (root) root.appendChild(style);
        else document.addEventListener('DOMContentLoaded', add);
    })();
})();
