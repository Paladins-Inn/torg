<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param String title = "Torg Codex Administration"
@param de.paladinsinn.torg.codex.web.notification.CsrfViewModel csrf = null
@param de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel toastRegion = null
@param String editor = null
@param java.util.List<de.paladinsinn.torg.codex.web.admin.EditorialViews.Option> areas = java.util.List.of()
@param boolean navigation = true
@param gg.jte.Content content
@param gg.jte.Content head = null
@param gg.jte.Content scripts = null

!{var effectiveRegion = toastRegion != null ? toastRegion : de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel.empty();}
!{var texts = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(java.util.Locale.UK);}
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    @if(csrf != null)
        <meta name="_csrf" content="${csrf.token()}">
        <meta name="_csrf_header" content="${csrf.headerName()}">
        <meta name="_csrf_parameter" content="${csrf.parameterName()}">
    @endif
    <title>${title}</title>
    <meta name="htmx-config" content='{"history":"reload"}'>
    <link rel="icon" href="/themes/codex/img/favicon.ico" sizes="48x48 32x32">
    <link rel="stylesheet" href="/webjars/bootstrap/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="/webjars/bootstrap-icons/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="/torg/css/messages.css">
    <link rel="stylesheet" href="/torg/css/history.css">
    <link rel="stylesheet" href="/torg/css/cookies.css">
    <link rel="stylesheet" href="/themes/codex/codex.css">
    <link rel="stylesheet" href="/themes/admin/admin.css">
    @if(head != null)
        ${head}
    @endif
</head>
<body class="codex-reader-theme codex-admin-theme" hx-history="false" hx-sync:inherited="queue last"
      hx-status:4xx:inherited="swap:none push:false replace:false"
      hx-status:5xx:inherited="swap:none push:false replace:false">
<%-- The consent dialog lies modally over the page until the visitor has decided about the cookies (ADR-067). --%>
@template.torg.cookies.notice(text = de.paladinsinn.torg.core.i18n.consent.CookieTexts.forLocale(java.util.Locale.UK))
<a class="codex-skip-link visually-hidden-focusable" href="#admin-main">Skip to main content</a>
<%-- The one live region of every page (A11Y-15, ADR-024): empty at page load, filled only by the shared messages.js,
     which announces each toast and each failed request once through it. --%>
<div id="codex-live" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true"></div>
@if(navigation)
    <div class="codex-top-bar d-flex d-lg-none align-items-center justify-content-between px-3 py-2">
        <a class="codex-sidebar-brand" href="/admin">
            <img src="/themes/codex/img/torg_logo.webp" alt="Torg Codex Administration" width="1080" height="305">
        </a>
        <div class="d-flex align-items-center gap-2">
            @template.torg.messages.bell(text = texts)
            <button class="btn btn-outline-light btn-sm" type="button" data-bs-toggle="offcanvas"
                    data-bs-target="#adminSidebar" aria-controls="adminSidebar" aria-label="Toggle navigation">
                <i class="bi bi-list fs-4" aria-hidden="true"></i>
            </button>
        </div>
    </div>
@endif
<div class="d-flex flex-column flex-lg-row codex-body-row">
    @if(navigation)
        @template.admin.layout.sidebar(areas = areas, editor = editor)
    @endif
    <div class="d-flex flex-column flex-grow-1" style="min-width: 0;">
        <%-- The shared toasts of torg-content (ADR-024). The hidden element names the live stream of the notification
             channel of the session for notifications.js. --%>
        @template.torg.messages.toastRegion(id = "admin-toast-container", storageKey = "torg.codex",
            history = true, owner = de.paladinsinn.torg.codex.api.security.CodexAdministration.historyOwner(), text = texts, live = "codex-live", main = "admin-main", toasts = @`
            <span hidden data-notification-channel data-stream-url="${effectiveRegion.streamEndpoint()}" data-ack-url="${effectiveRegion.ackEndpoint()}"></span>
            @template.admin.fragments.toasts(toasts = effectiveRegion.initialToasts())
        `)
        @template.torg.system-information.bar(bar = de.paladinsinn.torg.codex.systeminformation.CodexSystemInformation.bar())
        <main id="admin-main" class="codex-main container-fluid py-4" tabindex="-1">
            <div class="card codex-admin-surface">
                <div class="card-body p-3 p-lg-4">
                    ${content}
                </div>
            </div>
        </main>
        @if(navigation)
            <footer class="codex-site-footer border-top py-3 text-muted small">
                <div class="container-fluid">
                    <a class="link-secondary text-decoration-none" href="${de.paladinsinn.torg.core.i18n.consent.CookieConsentView.settingsUrl()}"><i class="bi bi-cookie me-1" aria-hidden="true"></i>Cookie Settings</a>
                </div>
            </footer>
        @endif
    </div>
</div>
<script src="/webjars/bootstrap/dist/js/bootstrap.bundle.min.js"></script>
<script src="/webjars/htmx.org/dist/htmx.min.js"></script>
<script src="/torg/js/time-zone.js" defer></script>
<script src="/torg/js/csrf.js"></script>
<script src="/torg/js/messages.js"></script>
<script src="/js/notifications.js"></script>
@if(scripts != null)
    ${scripts}
@endif
</body>
</html>
