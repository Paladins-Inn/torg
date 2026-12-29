/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Stores the time zone of the browser in a cookie, so the server can show times in it (torg-i18n, ADR-044).
 * Include it with <script src="/torg/js/time-zone.js" defer></script>. The optional attributes data-cookie (default
 * TORG_TZ, property torg.i18n.time-zone-cookie-name) and data-path (default /, for example the context path) change
 * the name and the path of the cookie. The visitor must allow the cookie (ADR-067): without the entry "tz" in the
 * consent cookie (attribute data-consent-cookie, default TORG_CONSENT), the script removes it. Without JavaScript the server falls back to its default zone.
 */
(function () {
    'use strict';
    var script = document.currentScript;
    var name = (script && script.getAttribute('data-cookie')) || 'TORG_TZ';
    var path = (script && script.getAttribute('data-path')) || '/';
    var consentName = (script && script.getAttribute('data-consent-cookie')) || 'TORG_CONSENT';
    var cookies = document.cookie ? document.cookie.split('; ') : [];
    var allowed = cookies.some(function (cookie) {
        return cookie.indexOf(consentName + '=1') === 0 && cookie.split('.').indexOf('tz') > 0;
    });
    if (!allowed) {
        document.cookie = name + '=; Path=' + path + '; Max-Age=0; SameSite=Lax';
        return;
    }
    var zone;
    try {
        zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    } catch (unsupported) {
        return;
    }
    if (!zone) {
        return;
    }
    var value = encodeURIComponent(zone);
    for (var i = 0; i < cookies.length; i++) {
        if (cookies[i] === name + '=' + value) {
            return;
        }
    }
    var cookie = name + '=' + value + '; Path=' + path + '; Max-Age=31536000; SameSite=Lax';
    if (window.location.protocol === 'https:') {
        cookie += '; Secure';
    }
    document.cookie = cookie;
})();
