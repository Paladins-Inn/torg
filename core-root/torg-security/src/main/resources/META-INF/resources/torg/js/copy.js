/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The button that copies the value of a field to the clipboard, for example a new API key (ADR-061, ADR-064):
 *
 *   <button type="button" hidden data-torg-copy="#field" data-torg-copy-status="#status"
 *           data-torg-copy-done="Copied." data-torg-copy-failed="Please copy it with Ctrl+C.">
 *       <i class="bi bi-clipboard" aria-hidden="true"></i>Copy</button>
 *
 * The button is hidden without JavaScript; this script shows it. After the copy, the icon becomes a check mark for a
 * short time, and the status element (role="status") says so. If the browser refuses the copy or offers no clipboard
 * (a page without HTTPS), the script selects the value of the field and shows the text for the copy by hand. The value
 * goes to the clipboard only: into no message, no history, and no log.
 */
(function () {
    'use strict';

    var ICON = 'bi-clipboard';
    var ICON_DONE = 'bi-check-lg';
    var DONE_MILLIS = 2000;
    var timers = new WeakMap();

    function say(button, text) {
        document.querySelector(button.getAttribute('data-torg-copy-status')).textContent = text;
    }

    function mark(button, done) {
        var icon = button.querySelector('.bi');
        icon.classList.toggle(ICON, !done);
        icon.classList.toggle(ICON_DONE, done);
    }

    function copied(button) {
        mark(button, true);
        say(button, button.getAttribute('data-torg-copy-done'));
        timers.set(button, window.setTimeout(function () {
            mark(button, false);
        }, DONE_MILLIS));
    }

    function refused(button, field) {
        field.focus();
        field.select();
        say(button, button.getAttribute('data-torg-copy-failed'));
    }

    function copy(button) {
        var field = document.querySelector(button.getAttribute('data-torg-copy'));
        window.clearTimeout(timers.get(button));
        mark(button, false);
        // An empty status first, so that a screen reader also announces the same text again.
        say(button, '');
        // Without a secure context, the browser has no navigator.clipboard.
        if (!navigator.clipboard) {
            refused(button, field);
            return;
        }
        navigator.clipboard.writeText(field.value).then(function () {
            copied(button);
        }, function () {
            refused(button, field);
        });
    }

    function start() {
        document.querySelectorAll('[data-torg-copy]').forEach(function (button) {
            button.hidden = false;
            button.addEventListener('click', function () {
                copy(button);
            });
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', start);
    } else {
        start();
    }
})();
