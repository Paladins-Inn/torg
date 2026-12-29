/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Makes the consent dialog modal (torg-i18n, ADR-067). The fragment torg/cookies/notice.jte includes this script
 * directly behind the dialog, so the page is never usable in between. Without a decision, neither the Escape key nor a
 * click beside the dialog closes it.
 */
(function () {
    'use strict';
    var dialog = document.getElementById('torg-cookies');
    if (!dialog || !dialog.showModal) {
        return;
    }
    var closable = dialog.getAttribute('data-closable') === 'true';

    function show() {
        dialog.removeAttribute('open');
        dialog.showModal();
    }

    dialog.addEventListener('cancel', function (event) {
        if (!closable) {
            event.preventDefault();
        }
    });
    dialog.addEventListener('close', function () {
        if (!closable) {
            // A browser may close a dialog on a repeated Escape without asking the page.
            show();
            return;
        }
        window.history.replaceState(window.history.state, '', dialog.querySelector('[data-torg-cookies-close]').href);
    });
    if (closable) {
        dialog.querySelector('[data-torg-cookies-close]').addEventListener('click', function (event) {
            event.preventDefault();
            dialog.close();
        });
    }
    show();
})();
