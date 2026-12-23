package com.ios.safari.engine

import org.json.JSONObject

object PasswordScripts {
    /** Tells the app when a sign-in box is touched and when a filled one is sent. Top page only. */
    val WATCH_JS = """
        (function() {
            if (window.top !== window || location.protocol !== 'https:' || !window.safariPasswords) return;
            function visible(e) { return e && e.offsetParent !== null; }
            function passwords(root) { return Array.prototype.filter.call(root.querySelectorAll('input[type=password]'), visible); }
            function nameField(pw) {
                var all = Array.prototype.slice.call((pw.form || document).querySelectorAll('input'));
                for (var i = all.indexOf(pw) - 1; i >= 0; i--) {
                    if (/^(text|email|tel)$/.test(all[i].type) && visible(all[i])) return all[i];
                }
                return null;
            }
            function send(m) { window.safariPasswords.postMessage(JSON.stringify(m)); }
            document.addEventListener('focusin', function(e) {
                var t = e.target;
                if (!t || t.tagName !== 'INPUT') return;
                var list = passwords(t.form || document);
                if (!list.length) return;
                var pw = t.type === 'password' ? t : list[0];
                if (t !== pw && t !== nameField(pw)) return;
                send({ type: 'focus', fresh: pw.autocomplete === 'new-password' });
            }, true);
            var last = '';
            function offer() {
                var list = passwords(document).filter(function(p) { return p.value; });
                if (!list.length) return;
                var pw = list[list.length - 1], name = nameField(list[0]);
                var key = (name ? name.value : '') + '\n' + pw.value;
                if (key === last) return;
                last = key;
                send({ type: 'save', user: name ? name.value : '', password: pw.value });
            }
            document.addEventListener('submit', offer, true);
            document.addEventListener('keydown', function(e) { if (e.key === 'Enter') offer(); }, true);
            document.addEventListener('click', function(e) {
                if (e.target && e.target.closest && e.target.closest('button, input[type=submit], [role=button]')) offer();
            }, true);
        })();
    """.trimIndent()

    /** Types into the sign-in boxes the way a keyboard would, so the page's own code notices. */
    fun fill(username: String?, password: String): String = """
        (function(user, pass) {
            var set = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
            function put(e, v) {
                set.call(e, v);
                e.dispatchEvent(new Event('input', { bubbles: true }));
                e.dispatchEvent(new Event('change', { bubbles: true }));
            }
            var boxes = Array.prototype.filter.call(document.querySelectorAll('input[type=password]'), function(e) { return e.offsetParent !== null; });
            if (!boxes.length) return;
            // A strong password goes in every "new password" box; a saved one only in the first
            (user === null ? boxes : [boxes[0]]).forEach(function(b) { put(b, pass); });
            if (user === null) return;
            var all = Array.prototype.slice.call((boxes[0].form || document).querySelectorAll('input'));
            for (var i = all.indexOf(boxes[0]) - 1; i >= 0; i--) {
                if (/^(text|email|tel)${'$'}/.test(all[i].type) && all[i].offsetParent !== null) { put(all[i], user); break; }
            }
        })(${username?.let { JSONObject.quote(it) } ?: "null"}, ${JSONObject.quote(password)});
    """.trimIndent()
}
