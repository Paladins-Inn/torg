(function () {
    'use strict';

    var DISPLAYED_KEY = 'torg.codex.displayedToasts';
    var PENDING_ACK_KEY = 'torg.codex.pendingToastAcks';
    var MAX_STORED_IDS = 200;
    var ACK_BATCH_LIMIT = 20;
    var ACK_RETRY_DELAY_MS = 1500;
    var HISTORY_KEY = 'torg.codex.notificationHistory';
    var MAX_HISTORY = 20;
    var BELL_RING_MS = 1900;
    var SEVERITY_ICONS = {
        info: 'bi-info-circle-fill',
        success: 'bi-check-circle-fill',
        warning: 'bi-exclamation-triangle-fill',
        error: 'bi-x-octagon-fill'
    };

    var activeEventSource = null;
    var unloading = false;
    var retryTimer = null;

    function readIdList(storageKey) {
        try {
            var raw = window.sessionStorage.getItem(storageKey);
            if (!raw) {
                return [];
            }
            var parsed = JSON.parse(raw);
            return Array.isArray(parsed) ? parsed : [];
        } catch (ignored) {
            return [];
        }
    }

    function writeIdList(storageKey, ids) {
        try {
            var trimmed = ids.length > MAX_STORED_IDS ? ids.slice(ids.length - MAX_STORED_IDS) : ids;
            window.sessionStorage.setItem(storageKey, JSON.stringify(trimmed));
        } catch (ignored) {
            // Storage unavailable or full.
        }
    }

    function hasDisplayed(id) {
        return readIdList(DISPLAYED_KEY).indexOf(id) !== -1;
    }

    function markDisplayed(id) {
        var list = readIdList(DISPLAYED_KEY);
        if (list.indexOf(id) === -1) {
            list.push(id);
            writeIdList(DISPLAYED_KEY, list);
        }
    }

    function enqueuePendingAck(id) {
        var list = readIdList(PENDING_ACK_KEY);
        if (list.indexOf(id) === -1) {
            list.push(id);
            writeIdList(PENDING_ACK_KEY, list);
        }
    }

    function removePendingAcks(ackedIds) {
        var remaining = readIdList(PENDING_ACK_KEY).filter(function (item) {
            return ackedIds.indexOf(item) === -1;
        });
        writeIdList(PENDING_ACK_KEY, remaining);
    }

    function scheduleAckRetry(ackUrl) {
        if (retryTimer || unloading || !ackUrl) {
            return;
        }
        retryTimer = window.setTimeout(function () {
            retryTimer = null;
            flushPendingAcks(ackUrl);
        }, ACK_RETRY_DELAY_MS);
    }

    function flushPendingAcks(ackUrl) {
        if (!ackUrl || unloading) {
            return;
        }
        if (window.TorgCsrf && !window.TorgCsrf.isSameOrigin(ackUrl)) {
            return;
        }
        var pending = readIdList(PENDING_ACK_KEY);
        if (!pending.length) {
            return;
        }
        var csrf = window.TorgCsrf ? window.TorgCsrf.readToken() : null;
        if (!csrf) {
            return;
        }
        var batch = pending.slice(0, ACK_BATCH_LIMIT);
        var params = new URLSearchParams();
        batch.forEach(function (id) {
            params.append('id', id);
        });
        var headers = { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' };
        headers[csrf.headerName] = csrf.token;

        window.fetch(ackUrl, {
            method: 'POST',
            credentials: 'same-origin',
            headers: headers,
            body: params.toString()
        }).then(function (response) {
            if (response.status === 204 || response.status === 200) {
                removePendingAcks(batch);
                if (readIdList(PENDING_ACK_KEY).length > 0) {
                    flushPendingAcks(ackUrl);
                }
            } else if (response.status >= 500) {
                scheduleAckRetry(ackUrl);
            }
        }).catch(function () {
            scheduleAckRetry(ackUrl);
        });
    }

    // --- Tab-local notification history behind the bell (ADR-024 decision 5) ---------------

    function historyEnabled() {
        var container = findToastContainer();
        return !!container && container.getAttribute('data-notification-history') === 'true';
    }

    function readHistory() {
        try {
            var raw = window.sessionStorage.getItem(HISTORY_KEY);
            var parsed = raw ? JSON.parse(raw) : [];
            return Array.isArray(parsed) ? parsed : [];
        } catch (ignored) {
            return [];
        }
    }

    function writeHistory(entries) {
        try {
            var trimmed = entries.length > MAX_HISTORY ? entries.slice(entries.length - MAX_HISTORY) : entries;
            window.sessionStorage.setItem(HISTORY_KEY, JSON.stringify(trimmed));
        } catch (ignored) {
            // Storage unavailable or full.
        }
    }

    function clearHistory() {
        try {
            window.sessionStorage.removeItem(HISTORY_KEY);
        } catch (ignored) {
            // Storage unavailable.
        }
    }

    function anyBellOpen() {
        return !!document.querySelector('[data-notification-bell] .dropdown-menu.show');
    }

    function isRootRelative(href) {
        return typeof href === 'string' && href.charAt(0) === '/' && href.charAt(1) !== '/' && href.charAt(1) !== '\\';
    }

    function textOf(root, selector) {
        var node = root.querySelector(selector);
        return node ? node.textContent.trim() : '';
    }

    function recordHistory(el) {
        if (!historyEnabled()) {
            return;
        }
        var id = el.getAttribute('data-notification-id');
        if (!id) {
            return;
        }
        var entries = readHistory();
        for (var i = 0; i < entries.length; i++) {
            if (entries[i].id === id) {
                return;
            }
        }
        var action = null;
        var reload = el.querySelector('[data-toast-action="reload"]');
        var link = el.querySelector('.toast-body a[href]');
        if (reload) {
            action = { kind: 'reload', label: reload.textContent.trim(), href: null };
        } else if (link && isRootRelative(link.getAttribute('href'))) {
            action = { kind: 'navigate', label: link.textContent.trim(), href: link.getAttribute('href') };
        }
        var severity = el.getAttribute('data-severity');
        entries.push({
            id: id,
            severity: SEVERITY_ICONS.hasOwnProperty(severity) ? severity : 'info',
            title: textOf(el, '.toast-header strong'),
            message: textOf(el, '.toast-body > div'),
            at: Date.now(),
            read: anyBellOpen(),
            action: action
        });
        writeHistory(entries);
        renderBells();
        ringBells();
    }

    function buildHistoryItem(entry) {
        var item = document.createElement('li');
        item.className = 'codex-notification-item codex-notification-item-' + entry.severity + ' px-3 py-2';
        item.setAttribute('data-notification-entry', entry.id);

        var row = document.createElement('div');
        row.className = 'd-flex gap-2';
        var icon = document.createElement('i');
        icon.className = 'bi ' + SEVERITY_ICONS[entry.severity];
        icon.setAttribute('aria-hidden', 'true');
        row.appendChild(icon);

        var body = document.createElement('div');
        body.className = 'flex-grow-1';
        var title = document.createElement('div');
        title.className = 'fw-semibold small';
        title.textContent = entry.title;
        body.appendChild(title);
        if (entry.message) {
            var message = document.createElement('div');
            message.className = 'small';
            message.textContent = entry.message;
            body.appendChild(message);
        }
        var time = document.createElement('div');
        time.className = 'small opacity-75';
        time.textContent = new Date(entry.at).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        body.appendChild(time);

        if (entry.action && entry.action.kind === 'reload') {
            var reloadButton = document.createElement('button');
            reloadButton.type = 'button';
            reloadButton.className = 'btn btn-sm btn-outline-dark mt-1';
            reloadButton.setAttribute('data-reload-page', '');
            reloadButton.textContent = entry.action.label;
            body.appendChild(reloadButton);
        } else if (entry.action && entry.action.kind === 'navigate' && isRootRelative(entry.action.href)) {
            var link = document.createElement('a');
            link.className = 'btn btn-sm btn-outline-dark mt-1';
            link.href = entry.action.href;
            link.textContent = entry.action.label;
            body.appendChild(link);
        }
        row.appendChild(body);
        item.appendChild(row);
        return item;
    }

    function renderBells() {
        var entries = readHistory();
        var unread = entries.filter(function (entry) {
            return !entry.read;
        }).length;
        var bells = document.querySelectorAll('[data-notification-bell]');
        Array.prototype.forEach.call(bells, function (bell) {
            var list = bell.querySelector('[data-notification-list]');
            var empty = bell.querySelector('[data-notification-empty]');
            var badge = bell.querySelector('[data-notification-unread]');
            var button = bell.querySelector('[data-bs-toggle="dropdown"]');
            if (list) {
                while (list.firstChild) {
                    list.removeChild(list.firstChild);
                }
                for (var i = entries.length - 1; i >= 0; i--) {
                    list.appendChild(buildHistoryItem(entries[i]));
                }
            }
            if (empty) {
                empty.classList.toggle('d-none', entries.length > 0);
            }
            if (badge) {
                badge.textContent = unread > 9 ? '9+' : String(unread);
                badge.classList.toggle('d-none', unread === 0);
            }
            if (button) {
                button.setAttribute('aria-label', unread > 0
                    ? 'Notifications (' + unread + ' unread)'
                    : 'Notifications');
            }
        });
    }

    function ringBells() {
        var bells = document.querySelectorAll('[data-notification-bell]');
        Array.prototype.forEach.call(bells, function (bell) {
            bell.classList.remove('codex-bell-ringing');
            // Force a reflow so the animation restarts for every new notification.
            void bell.offsetWidth;
            bell.classList.add('codex-bell-ringing');
            window.setTimeout(function () {
                bell.classList.remove('codex-bell-ringing');
            }, BELL_RING_MS);
        });
    }

    function markHistoryRead() {
        var entries = readHistory();
        var changed = false;
        entries.forEach(function (entry) {
            if (!entry.read) {
                entry.read = true;
                changed = true;
            }
        });
        if (changed) {
            writeHistory(entries);
        }
        renderBells();
    }

    function initBells() {
        if (!historyEnabled()) {
            clearHistory();
            return;
        }
        var bells = document.querySelectorAll('[data-notification-bell]');
        Array.prototype.forEach.call(bells, function (bell) {
            // The desktop sidebar is sticky and therefore its own stacking context: positioned
            // content (cards, sticky bars) and the toast region would paint over the open list.
            // Raise the sidebar only while the list is open, so it never covers modals otherwise.
            var sidebar = bell.closest('.codex-sidebar');
            if (sidebar) {
                bell.addEventListener('show.bs.dropdown', function () {
                    sidebar.classList.add('codex-sidebar-raised');
                });
                bell.addEventListener('hidden.bs.dropdown', function () {
                    sidebar.classList.remove('codex-sidebar-raised');
                });
            }
            bell.addEventListener('shown.bs.dropdown', markHistoryRead);
            var clear = bell.querySelector('[data-notification-clear]');
            if (clear) {
                clear.addEventListener('click', function () {
                    writeHistory([]);
                    renderBells();
                });
            }
        });
        renderBells();
    }

    // --- Live library sync indicator ---------------------------------------------------------

    function applySyncStatus(html) {
        var targets = document.querySelectorAll('[data-sync-status]');
        Array.prototype.forEach.call(targets, function (target) {
            var template = document.createElement('template');
            template.innerHTML = html;
            target.replaceChildren(template.content);
        });
        resumeIfInterrupted();
    }

    // --- Library sync actions (ADR-023) ------------------------------------------------------
    // An interrupted sync is restarted by the reader's own session: the browser sends one resume request per
    // interruption, the server restarts the run in that request. The cancel button stops a running sync.
    var SYNC_RESUME_URL = '/library/sync/resume';
    var SYNC_CANCEL_URL = '/library/sync/cancel';
    var resumeSent = false;

    function postSyncAction(url) {
        var csrf = window.TorgCsrf ? window.TorgCsrf.readToken() : null;
        if (!csrf) {
            return;
        }
        var headers = { 'HX-Request': 'true' };
        headers[csrf.headerName] = csrf.token;
        window.fetch(url, {
            method: 'POST',
            credentials: 'same-origin',
            headers: headers
        }).then(function (response) {
            return response.ok ? response.text() : '';
        }).then(function (html) {
            var container = findToastContainer();
            if (html && container) {
                appendToastFragment(container, html);
            }
        }).catch(function () {
            // The next page or status push shows the state again.
        });
    }

    function resumeIfInterrupted() {
        var interrupted = document.querySelector('[data-sync-status] [data-sync-state="interrupted"]');
        if (!interrupted) {
            resumeSent = false;
            return;
        }
        if (!resumeSent) {
            resumeSent = true;
            postSyncAction(SYNC_RESUME_URL);
        }
    }

    function activateToastElement(el, ackUrl) {
        var notificationId = el.getAttribute('data-notification-id');
        if (notificationId && hasDisplayed(notificationId)) {
            enqueuePendingAck(notificationId);
            if (el.parentNode) {
                el.parentNode.removeChild(el);
            }
            flushPendingAcks(ackUrl);
            return;
        }

        el.setAttribute('data-toast-init', 'ready');
        el.addEventListener('hidden.bs.toast', function () {
            if (window.bootstrap && window.bootstrap.Toast) {
                var existing = window.bootstrap.Toast.getInstance(el);
                if (existing) {
                    existing.dispose();
                }
            }
            if (el.parentNode) {
                el.parentNode.removeChild(el);
            }
        });

        var shown = false;
        if (window.bootstrap && window.bootstrap.Toast) {
            var autoHide = el.getAttribute('data-bs-autohide') === 'true';
            var delayMs = parseInt(el.getAttribute('data-bs-delay') || '0', 10);
            var instance = window.bootstrap.Toast.getOrCreateInstance(el, {
                autohide: autoHide,
                delay: autoHide && delayMs > 0 ? delayMs : 6000
            });
            instance.show();
            shown = true;
        } else {
            el.classList.add('show');
            shown = true;
        }

        if (shown) {
            recordHistory(el);
        }
        if (shown && notificationId && ackUrl) {
            markDisplayed(notificationId);
            enqueuePendingAck(notificationId);
            flushPendingAcks(ackUrl);
        }
    }

    function initContainerToasts(container) {
        if (!container) {
            return;
        }
        var ackUrl = container.getAttribute('data-ack-url');
        var pendingEls = Array.prototype.slice.call(
            container.querySelectorAll('.toast[data-toast-init="pending"]'));
        pendingEls.forEach(function (el) {
            activateToastElement(el, ackUrl);
        });
        if (ackUrl) {
            flushPendingAcks(ackUrl);
        }
    }

    function appendToastFragment(container, html) {
        if (!container || !html) {
            return;
        }
        var template = document.createElement('template');
        template.innerHTML = html;
        var nodes = Array.prototype.slice.call(template.content.querySelectorAll('.toast'));
        var ackUrl = container.getAttribute('data-ack-url');
        nodes.forEach(function (toastNode) {
            var id = toastNode.getAttribute('data-notification-id');
            if (id && (hasDisplayed(id) || container.querySelector('[data-notification-id="' + id + '"]'))) {
                enqueuePendingAck(id);
                flushPendingAcks(ackUrl);
                return;
            }
            container.appendChild(toastNode);
            activateToastElement(toastNode, ackUrl);
        });
    }

    function connectStream(container) {
        if (!container || typeof window.EventSource !== 'function') {
            return;
        }
        var streamUrl = container.getAttribute('data-stream-url');
        if (!streamUrl) {
            return;
        }
        if (window.TorgCsrf && !window.TorgCsrf.isSameOrigin(streamUrl)) {
            return;
        }
        closeStream();
        var source = new window.EventSource(streamUrl, { withCredentials: true });
        activeEventSource = source;

        source.addEventListener('toast', function (evt) {
            if (evt && evt.data) {
                appendToastFragment(container, evt.data);
            }
        });

        source.addEventListener('sync-status', function (evt) {
            if (evt && typeof evt.data === 'string') {
                applySyncStatus(evt.data);
            }
        });

        source.onerror = function () {
            if (unloading || source.readyState === window.EventSource.CLOSED) {
                closeStream();
            }
        };
    }

    function closeStream() {
        if (activeEventSource) {
            try {
                activeEventSource.close();
            } catch (ignored) {
                // Already closed.
            }
            activeEventSource = null;
        }
    }

    function findToastContainer() {
        return document.getElementById('codex-toast-container')
            || document.getElementById('admin-toast-container');
    }

    document.addEventListener('click', function (evt) {
        var trigger = evt.target && evt.target.closest
            ? evt.target.closest('[data-toast-action="reload"], [data-reload-page]')
            : null;
        if (trigger) {
            evt.preventDefault();
            window.location.reload();
            return;
        }
        var cancel = evt.target && evt.target.closest ? evt.target.closest('[data-sync-cancel]') : null;
        if (cancel) {
            evt.preventDefault();
            cancel.disabled = true;
            postSyncAction(SYNC_CANCEL_URL);
        }
    });

    window.addEventListener('pagehide', function () {
        unloading = true;
        closeStream();
    });
    window.addEventListener('beforeunload', function () {
        unloading = true;
        closeStream();
    });

    document.addEventListener('DOMContentLoaded', function () {
        initBells();
        var container = findToastContainer();
        if (container) {
            initContainerToasts(container);
            connectStream(container);
        }
        resumeIfInterrupted();
    });

    // htmx fires htmx:after:swap also when nothing was swapped (swap "none", for example after an error response).
    document.body.addEventListener('htmx:after:swap', function (evt) {
        var container = findToastContainer();
        var ctx = evt && evt.detail ? evt.detail.ctx : null;
        var swapped = !!ctx && String(ctx.swap || '').trim().split(/\s+/)[0] !== 'none'
            && !(ctx.response && ctx.response.status >= 400);
        if (container && swapped && ctx.target === container) {
            initContainerToasts(container);
        }
    });
})();
