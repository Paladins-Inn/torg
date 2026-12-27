/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * Progressive enhancement of every DCIS page (concept accessability.adoc, ADR-021, ADR-024):
 *
 * - The parameter "notice" of a redirect is removed from the address once the page shows the notification, so that a
 *   reload does not show it again.
 * - dcis.announce(text) puts a short status message into the one global live region #dcis-live of the layout. After an
 *   HTMX swap, a newly inserted element with data-announce announces its text, for example the number of found
 *   entries; the elements of the loaded page announce nothing.
 * - Notifications are Bootstrap toasts. The server renders the toast of a redirect visible, so it shows without
 *   JavaScript. Here Bootstrap takes it over: an INFO toast closes itself after its delay (data-bs-delay), a WARNING
 *   toast stays, and every toast can be closed by hand. Bootstrap pauses the delay while the pointer or the focus is
 *   on the toast. Showing a toast never moves the focus; a closed toast is removed from the page. A toast has no live
 *   role of its own: its title and text are announced once through the global live region.
 * - An HTMX request that the server answers with the event dcis-notice (header HX-Trigger, for example a missing
 *   object) stays on its page: dcis.notice(code) shows the toast of the notification from its template in the layout,
 *   and dcis.markError(source, target, code) puts an error mark with icon and text at the element of the request.
 * - The DOM event torg:announce (detail.message) of the shared scripts of torg-content, such as the image field, goes
 *   to dcis.announce.
 * - Any other failed HTMX request (a server error, a network error, or another client error) shows the toast
 *   request-failed and its error mark the same way (A11Y-19).
 * - A toast with an action (the login link) stays until closed (A11Y-15). When a toast closes while it has the focus,
 *   the focus moves to the main content instead of falling back to the start of the page.
 * - After an HTMX swap, htmx restores the focus on a control with an id. When the focused control was inside the
 *   swapped region and is gone, the focus moves to the heading of the new region, else to the region (A11Y-18).
 * - A link of the error summary of a form moves the focus to its field (A11Y-16).
 */
(function () {
    'use strict';

    var DEFAULT_DELAY_MS = 6000;
    /* The live region is emptied first and filled after this delay, so the same text is announced again. */
    var ANNOUNCE_DELAY_MS = 150;
    var NOTICE_EVENT = 'dcis-notice';
    var REQUEST_FAILED = 'request-failed';
    var CODE = /^[a-z][a-z-]*$/;

    var seen = new WeakSet();
    var requestTargets = new WeakMap();
    var marks = new WeakMap();
    var markCount = 0;

    var url = new URL(window.location.href);
    if (url.searchParams.has('notice')) {
        url.searchParams.delete('notice');
        window.history.replaceState(window.history.state, '', url.pathname + url.search + url.hash);
    }

    function announce(text) {
        var region = document.getElementById('dcis-live');
        var message = text == null ? '' : String(text).trim();
        if (!region || !message) {
            return false;
        }
        region.textContent = '';
        window.setTimeout(function () {
            region.textContent = message;
        }, ANNOUNCE_DELAY_MS);
        return true;
    }

    function toastText(el) {
        var title = el.querySelector('.toast-header strong');
        var body = el.querySelector('.dcis-toast-text');
        return [title, body].filter(function (part) {
            return part && part.textContent.trim();
        }).map(function (part) {
            return part.textContent.trim();
        }).join(': ');
    }

    function activateToast(el) {
        el.setAttribute('data-toast-init', 'ready');
        announce(toastText(el));
        if (!window.bootstrap || !window.bootstrap.Toast) {
            el.classList.add('show');
            return;
        }
        var autoHide = el.getAttribute('data-bs-autohide') === 'true';
        var delayMs = parseInt(el.getAttribute('data-bs-delay') || '0', 10);
        var focused = false;
        el.addEventListener('hide.bs.toast', function () {
            focused = el.contains(document.activeElement);
        });
        el.addEventListener('hidden.bs.toast', function () {
            var instance = window.bootstrap.Toast.getInstance(el);
            if (instance) {
                instance.dispose();
            }
            if (el.parentNode) {
                el.parentNode.removeChild(el);
            }
            if (focused) {
                focusMain();
            }
        });
        // The server rendered the toast visible; Bootstrap shows it again with its own transition and timer.
        el.classList.remove('show');
        window.bootstrap.Toast.getOrCreateInstance(el, {
            autohide: autoHide,
            delay: autoHide && delayMs > 0 ? delayMs : DEFAULT_DELAY_MS
        }).show();
    }

    function focusMain() {
        var main = document.getElementById('dcis-main');
        if (main) {
            main.focus({preventScroll: true});
        }
    }

    function focusRegion(region) {
        if (!region || !region.isConnected) {
            return null;
        }
        var heading = region.matches('h1, h2, h3, h4, h5, h6') ? region
            : region.querySelector('h1, h2, h3, h4, h5, h6');
        var target = heading || region;
        if (!target.hasAttribute('tabindex')) {
            target.setAttribute('tabindex', '-1');
        }
        target.focus();
        return target;
    }

    function lostFocus() {
        var active = document.activeElement;
        return !active || active === document.body || active === document.documentElement || !active.isConnected;
    }

    function focusField(id) {
        var field = id ? document.getElementById(id) : null;
        if (!field) {
            return null;
        }
        // A searchable select box is hidden; its control takes the focus instead (searchable-selects.js).
        if (field.tomselect && typeof field.tomselect.focus === 'function') {
            field.tomselect.focus();
        } else {
            field.focus();
        }
        return field;
    }

    function template(attribute, code) {
        return CODE.test(code || '') ? document.querySelector('template[' + attribute + '="' + code + '"]') : null;
    }

    function notice(code) {
        var source = template('data-dcis-toast-template', code);
        var container = document.getElementById('dcis-toast-container');
        if (!source || !container || !source.content.firstElementChild) {
            return null;
        }
        var toast = source.content.firstElementChild.cloneNode(true);
        toast.setAttribute('data-dcis-notice', code);
        container.appendChild(toast);
        activateToast(toast);
        return toast;
    }

    function describedBy(el, removed, added) {
        var ids = (el.getAttribute('aria-describedby') || '').split(/\s+/).filter(function (id) {
            return id && id !== removed;
        });
        if (added) {
            ids.push(added);
        }
        if (ids.length) {
            el.setAttribute('aria-describedby', ids.join(' '));
        } else {
            el.removeAttribute('aria-describedby');
        }
    }

    function markError(source, target, code) {
        var text = template('data-dcis-mark-template', code);
        var message = text ? text.content.textContent.trim() : '';
        // The affected place: the element that the answer would have filled, otherwise the element of the request.
        var place = target && target.isConnected && target !== document.body && target !== source ? target : null;
        // A form control cannot hold the mark (for example the select box whose options a request reloads): the mark
        // then stands after it, and the control refers to it like the element of the request.
        if (place && /^(INPUT|SELECT|TEXTAREA)$/.test(place.tagName)) {
            source = place;
            place = null;
        }
        var owner = place || source;
        if (!message || !owner || !owner.isConnected || owner === document.body || owner === document.documentElement) {
            return null;
        }
        var old = marks.get(owner);
        if (old && old.parentNode) {
            old.parentNode.removeChild(old);
        }
        var mark = document.createElement('span');
        mark.id = 'dcis-error-mark-' + (++markCount);
        mark.className = 'dcis-error-mark';
        mark.setAttribute('data-dcis-error-mark', code);
        var icon = document.createElement('i');
        icon.className = 'bi bi-exclamation-octagon-fill me-1';
        icon.setAttribute('aria-hidden', 'true');
        var label = document.createElement('span');
        label.textContent = message;
        mark.appendChild(icon);
        mark.appendChild(label);
        if (place) {
            place.insertBefore(mark, place.firstChild);
        } else {
            source.insertAdjacentElement('afterend', mark);
            describedBy(source, old ? old.id : null, mark.id);
            if (/^(INPUT|SELECT|TEXTAREA)$/.test(source.tagName)) {
                source.setAttribute('aria-invalid', 'true');
            }
        }
        marks.set(owner, mark);
        return mark;
    }

    /* A new request of the element clears the mark of its failed request, so a mark never outlives a retry. */
    function clearFailure(owner) {
        var mark = owner ? marks.get(owner) : null;
        if (!mark || mark.getAttribute('data-dcis-error-mark') !== REQUEST_FAILED) {
            return;
        }
        if (mark.parentNode) {
            mark.parentNode.removeChild(mark);
        }
        marks.delete(owner);
        if ((owner.getAttribute('aria-describedby') || '').split(/\s+/).indexOf(mark.id) >= 0) {
            describedBy(owner, mark.id, null);
            owner.removeAttribute('aria-invalid');
        }
    }

    function markSeen(root) {
        root.querySelectorAll('[data-announce]').forEach(function (el) {
            seen.add(el);
        });
    }

    function announceSwapped() {
        var latest = null;
        document.querySelectorAll('[data-announce]').forEach(function (el) {
            if (!seen.has(el)) {
                seen.add(el);
                latest = el;
            }
        });
        if (latest) {
            announce(latest.getAttribute('data-announce'));
        }
    }

    function resolve(target) {
        if (typeof target === 'string') {
            try {
                return document.querySelector(target);
            } catch (e) {
                return null;
            }
        }
        return target && target.nodeType === 1 ? target : null;
    }

    /* Shared scripts of torg-content, such as the image field, announce their status through this event. */
    document.addEventListener('torg:announce', function (event) {
        if (event.detail && announce(event.detail.message)) {
            event.preventDefault();
        }
    });

    window.dcis = window.dcis || {};
    window.dcis.announce = announce;
    window.dcis.notice = notice;
    window.dcis.markError = markError;

    markSeen(document);
    document.querySelectorAll('#dcis-toast-container .toast[data-toast-init="pending"]').forEach(activateToast);

    function requestFailed(ctx) {
        var source = ctx && ctx.sourceElement && ctx.sourceElement.nodeType === 1 ? ctx.sourceElement : null;
        if (!notice(REQUEST_FAILED)) {
            return;
        }
        markError(source, source ? requestTargets.get(source) || resolve(ctx.target) : null, REQUEST_FAILED);
    }

    document.addEventListener('htmx:before:request', function (event) {
        var ctx = event.detail && event.detail.ctx;
        if (ctx && ctx.sourceElement) {
            var target = resolve(ctx.target);
            requestTargets.set(ctx.sourceElement, target);
            clearFailure(ctx.sourceElement);
            clearFailure(target);
            var active = document.activeElement;
            // The region to focus after the swap if the focused control inside it disappears (A11Y-18).
            ctx.dcisFocusRegion = target && target.id && active && active !== document.body && target.contains(active)
                ? target.id : null;
        }
    });
    document.addEventListener('htmx:after:swap', function (event) {
        var ctx = event.detail && event.detail.ctx;
        if (ctx && ctx.dcisFocusRegion && lostFocus()) {
            focusRegion(document.getElementById(ctx.dcisFocusRegion));
        }
        announceSwapped();
    });
    // A failed request that the server does not answer with its own notification (A11Y-19): the answer of an error
    // status, or a network error or timeout; a request that the page aborted reports nothing. An answer that leads
    // elsewhere (HX-Redirect, HX-Location, HX-Refresh, for example the login of an ended session) reports nothing
    // either, and neither does an answer with the event dcis-notice, which shows its own notification.
    document.addEventListener('htmx:response:error', function (event) {
        var ctx = event.detail && event.detail.ctx;
        var hx = ctx && ctx.hx ? ctx.hx : {};
        if (hx.redirect || hx.location || hx.refresh === 'true'
                || (hx.trigger && String(hx.trigger).indexOf(NOTICE_EVENT) >= 0)) {
            return;
        }
        requestFailed(ctx);
    });
    document.addEventListener('htmx:error', function (event) {
        var ctx = event.detail && event.detail.ctx;
        if (ctx) {
            requestFailed(ctx);
        }
    });
    document.addEventListener('click', function (event) {
        var link = event.target && event.target.closest ? event.target.closest('a[data-dcis-error-field]') : null;
        if (link && focusField(link.getAttribute('data-dcis-error-field'))) {
            event.preventDefault();
        }
    });
    document.addEventListener(NOTICE_EVENT, function (event) {
        var code = event.detail && event.detail.code;
        if (!notice(code)) {
            return;
        }
        var source = event.target && event.target.nodeType === 1 ? event.target : null;
        markError(source, source ? requestTargets.get(source) : null, code);
    });
})();
