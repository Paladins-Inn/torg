/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The shared messages to users (ADR-024): toasts, their announcement, and the notification history behind the bell. It
 * belongs to the fragments torg/messages/*.jte and to /torg/css/messages.css and needs Bootstrap 5.3. Load it after
 * Bootstrap and before the scripts of the application.
 *
 * Toasts
 * - The toast region of the layout ([data-torg-toast-region]) carries the texts and settings as data attributes.
 * - INFO and SUCCESS close themselves after 6000 ms; WARNING, ERROR, and every toast with an action stay. Bootstrap
 *   pauses the delay while the pointer or the focus is on the toast. A rendered toast brings its delay (data-bs-delay):
 *   it is longer if the page shows the results of several changes, so the user reads one toast after the other.
 * - A toast has no live role: its title and text are announced once through the one live region of the layout. It never
 *   takes the focus. When a toast closes while it has the focus, the focus moves to the next toast, otherwise to the
 *   main landmark.
 * - An element with data-torg-message="<severity>" (and optionally data-torg-message-title) becomes a toast when the
 *   page loads and after an htmx swap. Without JavaScript it stays in the page as text. On a page that shows the text
 *   itself, the element carries the attribute hidden.
 * - An answer to an htmx request brings its toasts with the event torg:toasts (header HX-Trigger, detail.toasts), which
 *   UserToasts of torg-content writes.
 * - A failed htmx request that shows nothing (an error answer that is not swapped, a network error, or a timeout) shows
 *   an error toast, unless its target reports failures itself ([data-reports-failures]) or the region switches it off.
 *
 * History
 * - Every toast of a page for a signed-in user is stored in the session storage of the tab: at most 20 entries, below
 *   the storage key of the application. A page for a signed-out visitor clears them. Entries are rendered as text only.
 * - The history belongs to one user: it is stored with the opaque data-history-owner of the region. Before it is read or
 *   changed, a history of another owner, without an owner, or in another format is discarded, together with everything
 *   else below the storage key of the application. A region without an owner keeps no history.
 *
 * API: window.TorgMessages
 *   announce(text)        announces a short status text, of which only the latest counts. Another script can fire the
 *                         DOM event torg:announce (detail.message) instead, which is cancelled when it is handled.
 *   show(options)         shows a toast: severity, title, text, code, id, action {label, href}; no href reloads the page.
 *   activate(element)     shows a rendered toast inside the region.
 *   append(html)          shows the rendered toasts of an answer or a push message.
 *   showPending()         shows the toasts that a swap put into the region.
 * Events on the toast element, both bubble:
 *   torg:toast            before a toast shows; preventDefault() drops the toast.
 *   torg:toast-shown      after a toast has been shown and stored.
 */
(function () {
    'use strict';

    if (window.TorgMessages) {
        return;
    }

    var MAX_HISTORY = 20;
    var AUTO_HIDE_DELAY_MS = 6000;
    /* The live region is emptied first and filled after this delay, so the same text is announced again. */
    var ANNOUNCE_DELAY_MS = 150;
    var BELL_RING_MS = 1900;
    var WIDE = '(min-width: 992px)';
    var TOASTS_EVENT = 'torg:toasts';
    var ICONS = {
        info: 'bi-info-circle-fill',
        success: 'bi-check-circle-fill',
        warning: 'bi-exclamation-triangle-fill',
        error: 'bi-x-octagon-fill'
    };

    var announceTimer = null;
    var announceQueue = [];
    var idCount = 0;

    function region() {
        return document.querySelector('[data-torg-toast-region]');
    }

    function setting(name) {
        var container = region();
        return (container && container.getAttribute('data-' + name)) || '';
    }

    function severityOf(value) {
        return Object.prototype.hasOwnProperty.call(ICONS, value) ? value : 'info';
    }

    function list(nodes) {
        return Array.prototype.slice.call(nodes);
    }

    function element(tag, className, text) {
        var el = document.createElement(tag);
        el.className = className;
        if (text != null) {
            el.textContent = text;
        }
        return el;
    }

    function icon(name) {
        var el = element('i', 'bi ' + name);
        el.setAttribute('aria-hidden', 'true');
        return el;
    }

    function textOf(root, selector) {
        var node = root.querySelector(selector);
        return node ? node.textContent.trim() : '';
    }

    // --- Announcements ---------------------------------------------------------------------

    /* A short status text of another script: only the latest one counts. */
    function announce(text) {
        return enqueue(text, true);
    }

    function enqueue(text, status) {
        var live = document.getElementById(setting('live'));
        var message = text == null ? '' : String(text).trim();
        if (!live || !message) {
            return false;
        }
        // Toasts that arrive together are announced together, so none of them overwrites another. A newer status
        // replaces the waiting one, because the older one is no longer true.
        if (status) {
            announceQueue = announceQueue.filter(function (waiting) { return !waiting.status; });
        }
        announceQueue.push({ text: message, status: status });
        if (announceTimer === null) {
            live.textContent = '';
            announceTimer = window.setTimeout(function () {
                announceTimer = null;
                live.textContent = announceQueue.map(function (waiting) { return waiting.text; }).join(' ');
                announceQueue = [];
            }, ANNOUNCE_DELAY_MS);
        }
        return true;
    }

    function toastText(el) {
        return [textOf(el, '.toast-header strong'), textOf(el, '.torg-toast-text')].filter(function (part) {
            return part;
        }).join(': ');
    }

    // --- Toasts ----------------------------------------------------------------------------

    /* The focus target when a focused toast closes: the next toast, otherwise the main landmark. */
    function focusAfterToast(el) {
        var others = list(region().querySelectorAll('.toast.show')).filter(function (other) {
            return other !== el;
        });
        var target = others.length ? others[0].querySelector('.btn-close') : document.getElementById(setting('main'));
        if (target) {
            target.focus({ preventScroll: true });
        }
    }

    function activate(el) {
        el.setAttribute('data-toast-init', 'ready');
        if (!el.dispatchEvent(new CustomEvent('torg:toast', { bubbles: true, cancelable: true }))) {
            el.remove();
            return false;
        }
        if (window.bootstrap && window.bootstrap.Toast) {
            var hadFocus = false;
            var autoHide = el.getAttribute('data-bs-autohide') === 'true';
            el.addEventListener('hide.bs.toast', function () {
                hadFocus = el.contains(document.activeElement);
            });
            el.addEventListener('hidden.bs.toast', function () {
                window.bootstrap.Toast.getInstance(el).dispose();
                el.remove();
                if (hadFocus) {
                    focusAfterToast(el);
                }
            });
            // The server rendered the toast visible; Bootstrap shows it again with its own transition and timer.
            el.classList.remove('show');
            window.bootstrap.Toast.getOrCreateInstance(el, {
                autohide: autoHide,
                delay: parseInt(el.getAttribute('data-bs-delay'), 10) || AUTO_HIDE_DELAY_MS
            }).show();
        } else {
            el.classList.add('show');
        }
        enqueue(toastText(el), false);
        record(el);
        el.dispatchEvent(new CustomEvent('torg:toast-shown', { bubbles: true }));
        return true;
    }

    function actionControl(action, className) {
        var control;
        if (action.href) {
            control = element('a', className, action.label);
            control.href = action.href;
        } else {
            control = element('button', className, action.label);
            control.type = 'button';
            control.setAttribute('data-toast-action', 'reload');
            control.setAttribute('data-reload-page', '');
        }
        return control;
    }

    function build(options) {
        var severity = severityOf(options.severity);
        var stays = severity === 'warning' || severity === 'error' || !!options.action;
        var toast = element('div', 'toast torg-toast torg-toast-' + severity + ' border-0 mb-2');
        toast.setAttribute('data-severity', severity);
        toast.setAttribute('data-bs-autohide', String(!stays));
        toast.setAttribute('data-bs-delay', String(stays ? 0 : AUTO_HIDE_DELAY_MS));
        if (options.id) {
            toast.setAttribute('data-notification-id', options.id);
        }
        if (options.code) {
            toast.setAttribute('data-torg-toast-code', options.code);
        }
        var header = element('div', 'toast-header');
        header.appendChild(icon(ICONS[severity] + ' me-2'));
        header.appendChild(element('strong', 'me-auto', options.title || setting('text-' + severity)));
        var close = element('button', 'btn-close torg-toast-close');
        close.type = 'button';
        close.setAttribute('data-bs-dismiss', 'toast');
        close.setAttribute('aria-label', setting('text-close'));
        header.appendChild(close);
        toast.appendChild(header);
        var body = element('div', 'toast-body');
        body.appendChild(element('div', 'torg-toast-text', options.text || ''));
        if (options.action) {
            var actions = element('div', 'mt-2 pt-2 border-top');
            actions.appendChild(actionControl(options.action, 'btn btn-sm btn-light fw-semibold'));
            body.appendChild(actions);
        }
        toast.appendChild(body);
        return toast;
    }

    function show(options) {
        var container = region();
        if (!container) {
            return null;
        }
        var toast = build(options);
        container.appendChild(toast);
        return activate(toast) ? toast : null;
    }

    function append(html) {
        var container = region();
        if (!container || !html) {
            return;
        }
        var template = document.createElement('template');
        template.innerHTML = html;
        list(template.content.querySelectorAll('.toast')).forEach(function (toast) {
            container.appendChild(toast);
            activate(toast);
        });
    }

    function showPending() {
        var container = region();
        if (container) {
            list(container.querySelectorAll('.toast[data-toast-init="pending"]')).forEach(activate);
        }
    }

    /* Messages in the content of a page or of a swapped answer become toasts. */
    function convertMessages() {
        if (!region()) {
            return;
        }
        list(document.querySelectorAll('[data-torg-message]')).forEach(function (el) {
            var options = {
                severity: el.getAttribute('data-torg-message'),
                title: el.getAttribute('data-torg-message-title'),
                text: el.textContent.trim().replace(/\s+/g, ' ')
            };
            el.remove();
            show(options);
        });
    }

    // --- Notification history of the tab ---------------------------------------------------

    function historyKey() {
        return setting('storage-key') + '.notificationHistory';
    }

    function historyEnabled() {
        return setting('notification-history') === 'true' && historyOwner() !== '';
    }

    function historyOwner() {
        return setting('history-owner').trim();
    }

    function storedHistory() {
        try {
            var stored = JSON.parse(window.sessionStorage.getItem(historyKey()));
            return stored && stored.owner === historyOwner() && Array.isArray(stored.entries) ? stored.entries : null;
        } catch (ignored) {
            return null;
        }
    }

    /* The entries of the current user; the data of another user in this tab is discarded first. */
    function readHistory() {
        var entries = storedHistory();
        if (entries === null) {
            discardStorage();
            writeHistory([]);
            entries = [];
        }
        return entries;
    }

    function discardStorage() {
        try {
            var prefix = setting('storage-key') + '.';
            Object.keys(window.sessionStorage).forEach(function (key) {
                if (key.indexOf(prefix) === 0) {
                    window.sessionStorage.removeItem(key);
                }
            });
        } catch (ignored) {
            // The storage is not available.
        }
    }

    function writeHistory(entries) {
        try {
            window.sessionStorage.setItem(historyKey(), JSON.stringify({
                owner: historyOwner(),
                entries: entries.slice(-MAX_HISTORY)
            }));
        } catch (ignored) {
            // The storage is not available or full: the toast is shown, only the history misses it.
        }
    }

    function clearHistory() {
        try {
            window.sessionStorage.removeItem(historyKey());
        } catch (ignored) {
            // The storage is not available.
        }
    }

    function bells() {
        return list(document.querySelectorAll('[data-notification-bell]'));
    }

    function isRootRelative(href) {
        return typeof href === 'string' && /^\/(?![\/\\])/.test(href);
    }

    function record(el) {
        if (!historyEnabled()) {
            return;
        }
        var id = el.getAttribute('data-notification-id') || 'tab-' + Date.now() + '-' + (++idCount);
        var entries = readHistory();
        if (entries.some(function (entry) { return entry.id === id; })) {
            return;
        }
        var action = null;
        var reload = el.querySelector('[data-toast-action="reload"]');
        var link = el.querySelector('.toast-body a[href]');
        if (reload) {
            action = { label: reload.textContent.trim(), href: null };
        } else if (link && isRootRelative(link.getAttribute('href'))) {
            action = { label: link.textContent.trim(), href: link.getAttribute('href') };
        }
        entries.push({
            id: id,
            severity: severityOf(el.getAttribute('data-severity')),
            title: textOf(el, '.toast-header strong'),
            message: textOf(el, '.torg-toast-text'),
            at: Date.now(),
            read: !!document.querySelector('[data-notification-bell] .dropdown-menu.show'),
            action: action
        });
        writeHistory(entries);
        renderBells();
        ringBells();
    }

    function historyItem(entry) {
        var severity = severityOf(entry.severity);
        var item = element('li', 'torg-bell-item torg-bell-item-' + severity + ' px-3 py-2');
        item.setAttribute('data-notification-entry', entry.id);
        var row = element('div', 'd-flex gap-2');
        row.appendChild(icon(ICONS[severity]));
        var body = element('div', 'flex-grow-1');
        body.appendChild(element('div', 'fw-semibold small', entry.title));
        if (entry.message) {
            body.appendChild(element('div', 'small', entry.message));
        }
        body.appendChild(element('div', 'small', new Date(entry.at).toLocaleTimeString([],
            { hour: '2-digit', minute: '2-digit' })));
        if (entry.action && (entry.action.href == null || isRootRelative(entry.action.href))) {
            body.appendChild(actionControl(entry.action, 'btn btn-sm btn-outline-dark mt-1'));
        }
        row.appendChild(body);
        item.appendChild(row);
        return item;
    }

    function renderBells() {
        var entries = readHistory();
        var unread = entries.filter(function (entry) { return !entry.read; }).length;
        var label = unread > 0 ? setting('text-unread').replace('{0}', String(unread)) : setting('text-bell');
        bells().forEach(function (bell) {
            var items = bell.querySelector('[data-notification-list]');
            var badge = bell.querySelector('[data-notification-unread]');
            items.replaceChildren();
            entries.slice().reverse().forEach(function (entry) {
                items.appendChild(historyItem(entry));
            });
            bell.querySelector('[data-notification-empty]').classList.toggle('d-none', entries.length > 0);
            badge.textContent = unread > 9 ? '9+' : String(unread);
            badge.classList.toggle('d-none', unread === 0);
            bell.querySelector('[data-bs-toggle="dropdown"]').setAttribute('aria-label', label);
        });
    }

    function ringBells() {
        bells().forEach(function (bell) {
            bell.classList.remove('torg-bell-ringing');
            // Force a reflow so the animation restarts for every new notification.
            void bell.offsetWidth;
            bell.classList.add('torg-bell-ringing');
            window.setTimeout(function () {
                bell.classList.remove('torg-bell-ringing');
            }, BELL_RING_MS);
        });
    }

    function markRead() {
        writeHistory(readHistory().map(function (entry) {
            entry.read = true;
            return entry;
        }));
        renderBells();
    }

    function initBells() {
        if (!historyEnabled()) {
            clearHistory();
            return;
        }
        bells().forEach(function (bell) {
            var sidebar = bell.closest('aside');
            if (sidebar) {
                bell.addEventListener('show.bs.dropdown', function () {
                    sidebar.classList.add('torg-bell-raised');
                    // Beside the sidebar of a small screen is no room for the list: it opens above the bell there.
                    var wide = window.matchMedia(WIDE).matches;
                    bell.classList.toggle('dropend', wide);
                    bell.classList.toggle('dropup', !wide);
                });
                bell.addEventListener('hidden.bs.dropdown', function () {
                    sidebar.classList.remove('torg-bell-raised');
                });
            }
            bell.addEventListener('shown.bs.dropdown', markRead);
            bell.querySelector('[data-notification-clear]').addEventListener('click', function () {
                writeHistory([]);
                renderBells();
            });
        });
        renderBells();
    }

    // --- Failed htmx requests --------------------------------------------------------------

    function reportFailure() {
        // One open failure toast is enough; a further failure announces the message again.
        var open = region().querySelector('[data-torg-toast-code="request-failed"]');
        if (open) {
            enqueue(toastText(open), false);
            return;
        }
        show({
            severity: 'error',
            code: 'request-failed',
            title: setting('text-failed-title'),
            text: setting('text-failed')
        });
    }

    // htmx fires htmx:finally:request after every request, when the swap of the hx-status rules is known.
    function failedWithoutSwap(ctx) {
        var status = ctx.response ? ctx.response.status : 0;
        if (String((ctx.hx && ctx.hx.trigger) || '').indexOf(TOASTS_EVENT) >= 0) {
            return false;
        }
        if (status >= 400) {
            return String(ctx.swap || '').trim().split(/\s+/)[0] === 'none';
        }
        var state = String(ctx.status || '');
        // An aborted request (a newer request replaced it) is no failure; a timeout is one.
        var timedOut = !!ctx.request && !!ctx.request.signal && ctx.request.signal.reason === 'timeout';
        return state.indexOf('error') === 0 && (state.indexOf('AbortError') < 0 || timedOut);
    }

    document.addEventListener('htmx:finally:request', function (event) {
        var ctx = event.detail && event.detail.ctx;
        if (!ctx || setting('request-failures') !== 'true' || !failedWithoutSwap(ctx)) {
            return;
        }
        if (!(ctx.target && ctx.target.closest && ctx.target.closest('[data-reports-failures]'))) {
            reportFailure();
        }
    });

    // A swap can put rendered toasts into the region and messages into the content.
    document.addEventListener('htmx:after:swap', function () {
        showPending();
        convertMessages();
    });

    // The toasts of an answer to an htmx request (header HX-Trigger).
    document.addEventListener(TOASTS_EVENT, function (event) {
        ((event.detail && event.detail.toasts) || []).forEach(show);
    });

    document.addEventListener('torg:announce', function (event) {
        if (event.detail && announce(event.detail.message)) {
            event.preventDefault();
        }
    });

    document.addEventListener('click', function (event) {
        var reload = event.target && event.target.closest
            ? event.target.closest('[data-toast-action="reload"], [data-reload-page]') : null;
        if (reload) {
            event.preventDefault();
            window.location.reload();
        }
    });

    function init() {
        initBells();
        showPending();
        convertMessages();
    }

    window.TorgMessages = {
        announce: announce,
        show: show,
        activate: activate,
        append: append,
        showPending: showPending
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
