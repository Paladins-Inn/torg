<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.Frame frame
@param String title
@param gg.jte.Content content
@param gg.jte.Content head = null

!{var t = frame.t();}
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
    <title>${title} - ${frame.brand().name()}</title>
    @if(frame.brand().logoUrl() != null)
        <link rel="icon" type="image/webp" href="${frame.brand().logoUrl()}">
    @else
        <link rel="icon" href="data:,">
    @endif
    <link rel="stylesheet" href="${frame.ctx()}/webjars/bootstrap/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/webjars/bootstrap-icons/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/webjars/tom-select/dist/css/tom-select.bootstrap5.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/themes/dcis/dcis.css">
    @if(head != null)${head}@endif
</head>
<body class="${frame.brand().themeClass()}" hx-sync:inherited="queue last"
      hx-status:4xx:inherited="swap:none push:false replace:false"
      hx-status:5xx:inherited="swap:none push:false replace:false">
<a class="dcis-skip-link visually-hidden-focusable" href="#dcis-main">${t.text("nav.skip")}</a>
<div class="dcis-top-bar d-flex d-lg-none align-items-center justify-content-between px-3 py-2">
    @template.dcis.fragments.brand(brand = frame.brand(), cssClass = "dcis-brand", url = frame.homeUrl())
    <button class="btn btn-outline-light btn-sm" type="button" data-bs-toggle="offcanvas"
            data-bs-target="#dcisSidebar" aria-controls="dcisSidebar" aria-label="${t.text("nav.toggle")}">
        <i class="bi bi-list fs-4"></i>
    </button>
</div>
<div class="d-flex flex-column flex-lg-row dcis-body-row">
    @template.dcis.layout.sidebar(frame = frame)
    <div class="d-flex flex-column flex-grow-1" style="min-width: 0;">
        <%-- Notifications are toasts at the top centre of the content column (ADR-024, ADR-043). The notification of a
             redirect, for example a page that needs a login or does not exist, has its text from the bundles by a fixed
             code, never from the request. The toast is rendered visible, so it shows without JavaScript as well;
             dcis.js hands it to Bootstrap, which closes an INFO toast after its delay. --%>
        <div id="dcis-toast-container" class="toast-container position-fixed p-3 dcis-toast-region">
            @if(frame.notice() != null)
                !{var severity = frame.notice().severity();}
                <div class="toast show dcis-toast dcis-toast-${severity.cssName()} border-0 mb-2"
                     data-dcis-notice="${frame.notice().code()}"
                     data-toast-init="pending"
                     role="${severity.ariaRole()}"
                     aria-live="${severity.ariaLive()}"
                     aria-atomic="true"
                     data-bs-autohide="${String.valueOf(severity.autoHide())}"
                     data-bs-delay="${severity.delayMs()}">
                    <div class="toast-header">
                        <i class="bi ${severity.icon()} me-2" aria-hidden="true"></i>
                        <strong class="me-auto">${t.text(severity.key())}</strong>
                        <button type="button" class="btn-close dcis-toast-close" data-bs-dismiss="toast" aria-label="${t.text("notice.close")}"></button>
                    </div>
                    <div class="toast-body">
                        <div>${t.text(frame.notice().key())}</div>
                        @if(frame.notice().offersLogin() && !frame.signedIn())
                            <div class="mt-2 pt-2 border-top">
                                <a class="btn btn-sm btn-light fw-semibold" href="${frame.loginUrl()}"><i class="bi bi-key-fill me-1" aria-hidden="true"></i>${t.text("nav.login")}</a>
                            </div>
                        @endif
                    </div>
                </div>
            @endif
        </div>
        <main id="dcis-main" class="dcis-main container py-4" tabindex="-1">
            <div class="dcis-paper p-3 p-lg-4">
                ${content}
            </div>
        </main>
        @template.dcis.layout.footer(frame = frame)
    </div>
</div>
<script src="${frame.ctx()}/webjars/bootstrap/dist/js/bootstrap.bundle.min.js"></script>
<script src="${frame.ctx()}/webjars/htmx.org/dist/htmx.min.js"></script>
<script src="${frame.ctx()}/js/csrf.js"></script>
<%-- Select boxes with more than 20 entries become searchable (ADR-034); the texts of the control come from the bundles,
     with the placeholder {0} for the number of matches and the name of a chosen entry. --%>
<script src="${frame.ctx()}/webjars/tom-select/dist/js/tom-select.complete.min.js"></script>
<script src="${frame.ctx()}/js/searchable-selects.js" data-hint="${t.text("select.search.hint")}"
        data-results="${t.text("select.search.results", "{0}")}" data-no-results="${t.text("select.search.no-results")}"
        data-remove="${t.text("select.search.remove", "{0}")}"></script>
<script src="${frame.ctx()}/js/dcis.js"></script>
</body>
</html>
