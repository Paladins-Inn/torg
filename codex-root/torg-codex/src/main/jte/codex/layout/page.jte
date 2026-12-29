<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param String title = "Torg Codex"
@param de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel nav
@param de.paladinsinn.torg.codex.web.notification.CsrfViewModel csrf = null
@param de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel toastRegion = null
@param gg.jte.Content content
@param gg.jte.Content head = null
@param String lang = "en"

!{var effectiveCsrf = csrf != null ? csrf : (nav != null ? nav.csrf() : null);}
!{var effectiveRegion = toastRegion != null ? toastRegion : (nav != null && nav.toastRegion() != null ? nav.toastRegion() : de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel.empty());}
!{var signedIn = nav.signedIn() || de.paladinsinn.torg.codex.api.security.CodexAdministration.menu().userName() != null;}
!{var texts = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(java.util.Locale.UK);}
<!DOCTYPE html>
<html lang="${lang}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    @if(effectiveCsrf != null)
        <meta name="_csrf" content="${effectiveCsrf.token()}">
        <meta name="_csrf_header" content="${effectiveCsrf.headerName()}">
        <meta name="_csrf_parameter" content="${effectiveCsrf.parameterName()}">
    @endif
    <title>${title} - Torg Codex</title>
    <link rel="icon" href="/themes/codex/img/favicon.ico" sizes="48x48 32x32">
    <link rel="stylesheet" href="/webjars/bootstrap/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="/webjars/bootstrap-icons/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="/torg/css/messages.css">
    <link rel="stylesheet" href="/torg/css/history.css">
    <link rel="stylesheet" href="/torg/css/cookies.css">
    <link rel="stylesheet" href="/themes/codex/codex.css">
    @if(head != null)${head}@endif
</head>
<body class="codex-reader-theme" hx-sync:inherited="queue last"
      hx-status:4xx:inherited="swap:none push:false replace:false"
      hx-status:5xx:inherited="swap:none push:false replace:false">
<%-- The consent dialog lies modally over the page until the visitor has decided about the cookies (ADR-067). --%>
@template.torg.cookies.notice(text = de.paladinsinn.torg.core.i18n.consent.CookieTexts.forLocale(java.util.Locale.forLanguageTag(lang)))
<a class="codex-skip-link visually-hidden-focusable" href="#codex-main">Skip to main content</a>
<%-- The one live region of every page (A11Y-15, ADR-024): empty at page load, filled only by the shared messages.js,
     which announces each toast and each failed request once through it. --%>
<div id="codex-live" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true"></div>
<div class="codex-top-bar d-flex d-lg-none align-items-center justify-content-between px-3 py-2">
    <a class="codex-sidebar-brand" href="/">
        <img src="/themes/codex/img/torg_logo.webp" alt="Torg Codex" width="1080" height="305">
    </a>
    <div class="d-flex align-items-center gap-2">
        @if(nav.signedIn())
            <div data-sync-status aria-live="polite">@template.codex.fragments.syncStatus(indicator = effectiveRegion.syncIndicator())</div>
        @endif
        @if(signedIn)
            @template.torg.messages.bell(text = texts)
        @endif
        <button class="btn btn-outline-light btn-sm" type="button" data-bs-toggle="offcanvas"
                data-bs-target="#codexSidebar" aria-controls="codexSidebar" aria-label="Toggle navigation">
            <i class="bi bi-list fs-4" aria-hidden="true"></i>
        </button>
    </div>
</div>
<div class="d-flex flex-column flex-lg-row codex-body-row">
    @template.codex.layout.sidebar(nav = nav, syncIndicator = effectiveRegion.syncIndicator())
    <div class="d-flex flex-column flex-grow-1" style="min-width: 0;">
        <%-- The shared toasts of torg-content (ADR-024). The hidden element names the live stream of the notification
             channel of the session for notifications.js. --%>
        @template.torg.messages.toastRegion(id = "codex-toast-container", storageKey = "torg.codex",
            history = signedIn, owner = de.paladinsinn.torg.codex.api.security.CodexAdministration.historyOwner(), text = texts, live = "codex-live", main = "codex-main", toasts = @`
            <span hidden data-notification-channel data-stream-url="${effectiveRegion.streamEndpoint()}" data-ack-url="${effectiveRegion.ackEndpoint()}"></span>
            @template.codex.fragments.toasts(toasts = effectiveRegion.initialToasts())
        `)
        @template.torg.system-information.bar(bar = de.paladinsinn.torg.codex.systeminformation.CodexSystemInformation.bar())
        <main id="codex-main" class="codex-main container py-4" tabindex="-1">
            ${content}
        </main>
        @template.codex.layout.footer()
    </div>
</div>
<script src="/webjars/bootstrap/dist/js/bootstrap.bundle.min.js"></script>
<script src="/webjars/htmx.org/dist/htmx.min.js"></script>
<script src="/torg/js/time-zone.js" defer></script>
<script src="/torg/js/csrf.js"></script>
<script src="/torg/js/copy.js" defer></script>
<script src="/torg/js/messages.js"></script>
<script src="/js/notifications.js"></script>
<script>
    function initCodexTooltips(root) {
        if (!window.bootstrap || !window.bootstrap.Tooltip) {
            return;
        }
        (root || document).querySelectorAll('[data-bs-toggle="tooltip"]').forEach(function (el) {
            window.bootstrap.Tooltip.getOrCreateInstance(el);
        });
    }
    function announceCatalogStatus(target, message) {
        var statusRegion = document.getElementById('catalog-status');
        if (!statusRegion || !target || target.id !== 'catalog-results') {
            return;
        }
        statusRegion.textContent = message;
    }
    function announceCatalogResults(target) {
        var source = target ? target.querySelector('[data-announce]') : null;
        announceCatalogStatus(target, source ? source.getAttribute('data-announce') : '');
    }
    document.addEventListener('DOMContentLoaded', function () { initCodexTooltips(document); });
    function htmxTarget(evt) {
        return evt.detail && evt.detail.ctx ? evt.detail.ctx.target : null;
    }
    // htmx fires htmx:after:swap also when nothing was swapped (swap "none", for example after an error response).
    function htmxSwapped(evt) {
        var ctx = evt.detail && evt.detail.ctx;
        var status = ctx && ctx.response ? ctx.response.status : 0;
        return !!ctx && String(ctx.swap || '').trim().split(/\s+/)[0] !== 'none' && status < 400;
    }
    // A11Y-18: a sort link, a pager link, or the page-size select lies inside #catalog-results, which htmx replaces.
    // Before the swap the focused control is remembered; after it, the focus goes to the same control (by id, otherwise
    // by its accessible name), else to the current page of the pager, else to the result summary.
    var catalogFocus = null;
    function sameControl(target, focus) {
        var byId = focus.id ? document.getElementById(focus.id) : null;
        if (byId && target.contains(byId)) {
            return byId;
        }
        var named = Array.prototype.filter.call(target.querySelectorAll('a[aria-label], button[aria-label]'),
            function (el) {
                return focus.label && el.getAttribute('aria-label') === focus.label;
            });
        return named[0] || target.querySelector('#catalog-pagination [aria-current="page"]')
            || target.querySelector('[data-catalog-focus]');
    }
    document.body.addEventListener('htmx:before:swap', function (evt) {
        var target = htmxTarget(evt);
        var active = document.activeElement;
        catalogFocus = target && target.id === 'catalog-results' && active && active !== target && target.contains(active)
            ? { id: active.id, label: active.getAttribute('aria-label') }
            : null;
    });
    function restoreCatalogFocus(target) {
        var focus = catalogFocus;
        catalogFocus = null;
        if (!focus || !target || target.id !== 'catalog-results' || target.contains(document.activeElement)) {
            return;
        }
        var next = sameControl(target, focus);
        if (next) {
            next.focus();
        }
    }
    document.body.addEventListener('htmx:after:swap', function (evt) {
        if (!htmxSwapped(evt)) {
            return;
        }
        initCodexTooltips(htmxTarget(evt));
        announceCatalogResults(htmxTarget(evt));
        restoreCatalogFocus(htmxTarget(evt));
    });
    document.body.addEventListener('htmx:response:error', function (evt) {
        announceCatalogStatus(htmxTarget(evt), 'Could not update results. Please try again.');
    });
    document.body.addEventListener('htmx:error', function (evt) {
        announceCatalogStatus(htmxTarget(evt), 'Could not update results. Please try again.');
    });
</script>
</body>
</html>
