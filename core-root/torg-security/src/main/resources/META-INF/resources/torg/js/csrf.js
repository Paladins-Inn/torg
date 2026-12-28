/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

/*
 * The CSRF token of the page for htmx (ADR-020, ADR-064). A layout that loads htmx renders the token of the request as
 * the meta elements _csrf, _csrf_header, and _csrf_parameter; this script adds it as a header to every htmx request
 * that changes something and stays on the origin of the page. Without the meta elements it adds nothing, and the
 * server refuses the request. Load it on every page that loads htmx.
 *
 * window.TorgCsrf gives the token to the scripts of the application that send their own requests.
 */
(function () {
    'use strict';

    var SAFE_METHODS = { GET: true, HEAD: true, OPTIONS: true, TRACE: true };

    function readMetaContent(name) {
        var el = document.querySelector('meta[name="' + name + '"]');
        return el ? el.getAttribute('content') : null;
    }

    function readToken() {
        var token = readMetaContent('_csrf');
        var headerName = readMetaContent('_csrf_header') || 'X-CSRF-TOKEN';
        var parameterName = readMetaContent('_csrf_parameter') || '_csrf';
        if (!token) {
            return null;
        }
        return {
            token: token,
            headerName: headerName,
            parameterName: parameterName
        };
    }

    function isSameOrigin(targetUrl) {
        if (!targetUrl) {
            return true;
        }
        try {
            var resolved = new URL(String(targetUrl), window.location.origin);
            return resolved.origin === window.location.origin;
        } catch (ignored) {
            return false;
        }
    }

    // htmx 4 hands the request over as event.detail.ctx.request (method, action, headers).
    document.addEventListener('htmx:config:request', function (event) {
        var ctx = event && event.detail && event.detail.ctx;
        var request = ctx && ctx.request;
        if (!request || !request.headers) {
            return;
        }
        var verb = String(request.method || 'GET').toUpperCase();
        if (SAFE_METHODS[verb]) {
            return;
        }
        if (!isSameOrigin(request.action)) {
            return;
        }
        var csrf = readToken();
        if (csrf) {
            request.headers[csrf.headerName] = csrf.token;
        }
    });

    window.TorgCsrf = {
        readToken: readToken,
        isSameOrigin: isSameOrigin
    };
})();
