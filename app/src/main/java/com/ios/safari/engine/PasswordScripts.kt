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
            function fieldKind(e) {
                var a = (e.getAttribute('autocomplete') || '').toLowerCase().split(' ').pop();
                if (a.indexOf('cc-') === 0) return 'card';
                if (/^(name|given-name|family-name|email|tel|tel-national|street-address|address-line1|address-line2|address-level1|address-level2|postal-code|country|country-name)${'$'}/.test(a)) return 'contact';
                return null;
            }
            function send(m) { window.safariPasswords.postMessage(JSON.stringify(m)); }
            document.addEventListener('focusin', function(e) {
                var t = e.target;
                if (!t || (t.tagName !== 'INPUT' && t.tagName !== 'SELECT')) return;
                var kind = fieldKind(t);
                if (kind && !passwords(t.form || document).length) { send({ type: kind }); return; }
                if (t.tagName !== 'INPUT') return;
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

    private val setter = """
            var proto = { INPUT: HTMLInputElement.prototype, SELECT: HTMLSelectElement.prototype, TEXTAREA: HTMLTextAreaElement.prototype };
            function put(e, v) {
                if (e.tagName === 'SELECT') {
                    var hit = Array.prototype.filter.call(e.options, function(o) {
                        return o.value == v || o.text.trim() == v || (+o.value === +v && !isNaN(+v));
                    })[0];
                    if (!hit) return;
                    v = hit.value;
                }
                Object.getOwnPropertyDescriptor(proto[e.tagName], 'value').set.call(e, v);
                e.dispatchEvent(new Event('input', { bubbles: true }));
                e.dispatchEvent(new Event('change', { bubbles: true }));
            }
    """.trimIndent()

    /** Fills each field that says what it wants with the answer in [values], keyed by autocomplete name. */
    fun fillFields(values: Map<String, String>): String = """
        (function(values) {
            $setter
            var focused = document.activeElement;
            var scope = (focused && focused.form) || document;
            Array.prototype.forEach.call(scope.querySelectorAll('input, select, textarea'), function(e) {
                var a = (e.getAttribute('autocomplete') || '').toLowerCase().split(' ').pop();
                if (values.hasOwnProperty(a) && values[a] && e.offsetParent !== null) put(e, values[a]);
            });
        })(${JSONObject(values)});
    """.trimIndent()

    fun contactValues(c: com.ios.safari.data.ContactInfo): Map<String, String> {
        val name = c.name.trim()
        val street = c.address.trim()
        return mapOf(
            "name" to name, "given-name" to name.substringBefore(' '), "family-name" to name.substringAfter(' ', ""),
            "email" to c.email, "tel" to c.phone, "tel-national" to c.phone,
            "street-address" to street, "address-line1" to street, "address-level2" to c.city,
            "address-level1" to c.region, "postal-code" to c.postalCode, "country" to c.country, "country-name" to c.country
        )
    }

    fun cardValues(card: com.ios.safari.data.SavedCard): Map<String, String> {
        val month = "%02d".format(java.util.Locale.ROOT, card.expiryMonth)
        return mapOf(
            "cc-number" to card.number, "cc-name" to card.name,
            "cc-given-name" to card.name.substringBefore(' '), "cc-family-name" to card.name.substringAfter(' ', ""),
            "cc-exp-month" to month, "cc-exp-year" to card.expiryYear.toString(),
            "cc-exp" to month + "/" + (card.expiryYear % 100).toString().padStart(2, '0')
        )
    }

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
