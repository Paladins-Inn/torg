/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The notifications of the Torg Codex (ADR-023, ADR-024) on top of the shared messages /torg/js/messages.js, which show
 * and announce the toasts, keep the history of the tab, and report failed htmx requests:
 *
 * - The live stream (server-sent events) of the notification channel of the session pushes toasts and the state of the
 *   library sync. The hidden element [data-notification-channel] in the toast region names the stream and the
 *   acknowledgement URL.
 * - A pending toast is shown once per tab: its id is remembered in the session storage, and the server gets an
 *   acknowledgement, so it drops the toast from the channel. A toast that was shown before is only acknowledged again.
 * - The indicator of the library sync follows the stream; an interrupted sync resumes once, and a running one can be
 *   cancelled.
 * - After an htmx swap, the text of data-announce of the swapped element (or of the first such element inside it) is
 *   announced through the live region, for example the number of profiles found or "Preview updated." (A11Y-20). A
 *   target with data-announces-itself, the catalog results with their own status region, is left out.
 */
(function () {
    'use strict';

    var messages = window.TorgMessages;
    if (!messages) {
        return;
    }

    var DISPLAYED_KEY = 'torg.codex.displayedToasts';
    var PENDING_ACK_KEY = 'torg.codex.pendingToastAcks';
    var MAX_STORED_IDS = 200;
    var ACK_BATCH_LIMIT = 20;
    var ACK_RETRY_DELAY_MS = 1500;

    var activeEventSource = null;
    var unloading = false;
    var retryTimer = null;

    /** Other scripts of the page announce their short messages through the same live region (A11Y-20). */
    window.codexAnnounce = messages.announce;

    function channel(name) {
        var element = document.querySelector('[data-notification-channel]');
        return element ? element.getAttribute(name) : null;
    }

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

    // --- Hooks into the shared toasts --------------------------------------------------------

    document.addEventListener('torg:toast', function (evt) {
        var id = evt.target.getAttribute('data-notification-id');
        if (id && hasDisplayed(id)) {
            evt.preventDefault();
            enqueuePendingAck(id);
            flushPendingAcks(channel('data-ack-url'));
        }
    });

    document.addEventListener('torg:toast-shown', function (evt) {
        var id = evt.target.getAttribute('data-notification-id');
        var ackUrl = channel('data-ack-url');
        if (id && ackUrl) {
            markDisplayed(id);
            enqueuePendingAck(id);
            flushPendingAcks(ackUrl);
        }
    });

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
        }).then(messages.append).catch(function () {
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

    function connectStream() {
        var streamUrl = channel('data-stream-url');
        if (!streamUrl || typeof window.EventSource !== 'function') {
            return;
        }
        if (window.TorgCsrf && !window.TorgCsrf.isSameOrigin(streamUrl)) {
            return;
        }
        closeStream();
        var source = new window.EventSource(streamUrl, { withCredentials: true });
        activeEventSource = source;

        source.addEventListener('toast', function (evt) {
            messages.append(evt.data);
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

    document.addEventListener('click', function (evt) {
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
        flushPendingAcks(channel('data-ack-url'));
        connectStream();
        resumeIfInterrupted();
    });

    function announceSwapped(target) {
        if (!target || !target.matches || target.closest('[data-announces-itself]')) {
            return;
        }
        var source = target.matches('[data-announce]') ? target : target.querySelector('[data-announce]');
        if (source) {
            messages.announce(source.getAttribute('data-announce'));
        }
    }

    // Refusals (403, 409, 422) that an hx-status rule swaps on purpose carry their own announcement.
    function swappedContent(ctx) {
        var status = ctx.response ? ctx.response.status : 0;
        return String(ctx.swap || '').trim().split(/\s+/)[0] !== 'none' && (status < 400 || status === 403
            || status === 409 || status === 422);
    }

    // htmx fires htmx:after:swap also when nothing was swapped (swap "none", for example after an error response).
    document.body.addEventListener('htmx:after:swap', function (evt) {
        var ctx = evt && evt.detail ? evt.detail.ctx : null;
        if (ctx && swappedContent(ctx)) {
            announceSwapped(ctx.target);
        }
    });
})();
