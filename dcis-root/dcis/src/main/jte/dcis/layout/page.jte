<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.Frame frame
@param String title
@param gg.jte.Content content
@param gg.jte.Content head = null
@param boolean failed = false

!{var t = frame.t();}
!{var messages = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(t.locale());}
!{var selects = de.paladinsinn.torg.core.content.text.SearchableSelectTexts.forLocale(t.locale());}
<!DOCTYPE html>
<html lang="${t.languageTag()}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    @if(frame.csrf() != null)
        <meta name="_csrf" content="${frame.csrf().token()}">
        <meta name="_csrf_header" content="${frame.csrf().headerName()}">
        <meta name="_csrf_parameter" content="${frame.csrf().parameterName()}">
    @endif
    <%-- A page that shows the errors of a refused form starts its title with "Error:" (A11Y-16). --%>
    <title>@if(failed)${t.text("form.error-title")} @endif${title} - ${frame.brand().name()}</title>
    @if(frame.brand().iconUrl() != null)
        <%-- The favicon of the faction, else the cosm logo (ADR-042); the URL changes with every new image. --%>
        <link rel="icon" type="${frame.brand().iconType()}" href="${frame.brand().iconUrl()}">
    @else
        <link rel="icon" href="data:,">
    @endif
    <link rel="stylesheet" href="${frame.ctx()}/webjars/bootstrap/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/webjars/bootstrap-icons/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/webjars/tom-select/dist/css/tom-select.bootstrap5.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/torg/css/messages.css">
    <link rel="stylesheet" href="${frame.ctx()}/torg/css/history.css">
    <link rel="stylesheet" href="${frame.ctx()}/torg/css/cookies.css">
    <link rel="stylesheet" href="${frame.ctx()}/themes/dcis/dcis.css">
    @if(head != null)${head}@endif
</head>
<body class="${frame.brand().themeClass()}" hx-sync:inherited="queue last"
      hx-status:4xx:inherited="swap:none push:false replace:false"
      hx-status:5xx:inherited="swap:none push:false replace:false">
<%-- The consent dialog lies modally over the page until the visitor has decided about the cookies (ADR-067). --%>
@template.torg.cookies.notice(text = de.paladinsinn.torg.core.i18n.consent.CookieTexts.forLocale(t.locale()))
<a class="dcis-skip-link visually-hidden-focusable" href="#dcis-main">${t.text("nav.skip")}</a>
<%-- The one live region of every page (concept accessability.adoc): empty at page load, filled only by the shared
     messages.js with short status messages, for example the number of found entries after an HTMX swap or the text of
     a toast. --%>
<div id="dcis-live" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true"></div>
<div class="dcis-top-bar d-flex d-lg-none align-items-center justify-content-between px-3 py-2">
    @template.dcis.fragments.brand(brand = frame.brand(), cssClass = "dcis-brand", url = frame.homeUrl())
    <div class="d-flex align-items-center gap-2">
        @if(frame.signedIn())
            @template.torg.messages.bell(text = messages)
        @endif
        <button class="btn btn-outline-light btn-sm" type="button" data-bs-toggle="offcanvas"
                data-bs-target="#dcisSidebar" aria-controls="dcisSidebar" aria-label="${t.text("nav.toggle")}">
            <i class="bi bi-list fs-4" aria-hidden="true"></i>
        </button>
    </div>
</div>
<div class="d-flex flex-column flex-lg-row dcis-body-row">
    @template.dcis.layout.sidebar(frame = frame)
    <div class="d-flex flex-column flex-grow-1" style="min-width: 0;">
        <%-- The system information of the administrators (ADR-059): a fixed bar above the content, for every visitor. --%>
        @template.torg.system-information.bar(bar = frame.systemInformation(), label = t.text("system-information.bar.label"))
        <%-- Notifications are the shared toasts of torg-content at the top centre of the content column (ADR-024,
             ADR-043). The notification of a redirect, for example a page that needs a login or does not exist, has its
             text from the bundles by a fixed code, never from the request. It is rendered visible, so it shows without
             JavaScript as well. dcis.js reports failed HTMX requests itself, with an error mark. --%>
        @template.torg.messages.toastRegion(id = "dcis-toast-container", storageKey = "torg.dcis",
            history = frame.signedIn(), owner = de.paladinsinn.torg.dcis.web.ProfileLayout.historyOwner(), text = messages, live = "dcis-live", main = "dcis-main", requestFailures = false,
            toasts = @`
            @if(frame.notice() != null)
                @template.dcis.fragments.toast(t = t, notice = frame.notice(), visible = true,
                    loginUrl = frame.notice().offersLogin() && !frame.signedIn() ? frame.loginUrl() : null)
            @endif
        `)
        <main id="dcis-main" class="dcis-main container py-4" tabindex="-1">
            <div class="dcis-paper p-3 p-lg-4">
                ${content}
            </div>
        </main>
        @template.dcis.layout.footer(frame = frame)
    </div>
</div>
<%-- The notifications that an HTMX request shows in place (Notice.inPlace): the toast and the text of the error mark
     at the element of the request, cloned by dcis.notice(). --%>
@for(var inPlace : de.paladinsinn.torg.dcis.web.model.Notice.values())
    @if(inPlace.inPlace())
        <template data-dcis-toast-template="${inPlace.code()}">@template.dcis.fragments.toast(t = t, notice = inPlace, visible = false)</template>
        <template data-dcis-mark-template="${inPlace.code()}">${t.text(inPlace.markKey())}</template>
    @endif
@endfor
<script src="${frame.ctx()}/webjars/bootstrap/dist/js/bootstrap.bundle.min.js"></script>
<script src="${frame.ctx()}/webjars/htmx.org/dist/htmx.min.js"></script>
<%-- The time zone of the browser for anonymous visitors and for the first login (torg-i18n, ADR-044). --%>
<script src="${frame.ctx()}/torg/js/time-zone.js" defer></script>
<script src="${frame.ctx()}/torg/js/csrf.js"></script>
<%-- The copy button of one-time secrets, for example a new API key (torg-security, ADR-064). --%>
<script src="${frame.ctx()}/torg/js/copy.js" defer></script>
<%-- Drag-and-drop, paste, and a preview for the shared image field (torg-content, ADR-042); its status messages reach
     the live region through the event torg:announce, which dcis.js passes on. --%>
<script src="${frame.ctx()}/torg/js/image-field.js" defer></script>
<%-- The framing of the shared image field (focal point or frame, Cropper.js 2 from the WebJar cropperjs, ADR-042). --%>
<script type="module" src="${frame.ctx()}/torg/js/image-framing.js"></script>
<%-- Select boxes with more than 20 entries become searchable (torg-content, ADR-034); the script fills the placeholder
     {0} of its texts with the number of matches or the name of a chosen entry. --%>
<script src="${frame.ctx()}/webjars/tom-select/dist/js/tom-select.complete.min.js"></script>
<script src="${frame.ctx()}/torg/js/searchable-selects.js" data-hint="${selects.apply("searchable-selects.hint")}"
        data-results="${selects.apply("searchable-selects.results")}" data-no-results="${selects.apply("searchable-selects.no-results")}"
        data-remove="${selects.apply("searchable-selects.remove")}"></script>
<%-- The shared toasts and the notification history (ADR-024). --%>
<script src="${frame.ctx()}/torg/js/messages.js"></script>
<script src="${frame.ctx()}/js/dcis.js"></script>
</body>
</html>
