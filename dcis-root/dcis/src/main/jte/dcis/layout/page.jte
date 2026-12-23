<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.dcis.web.model.Notice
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
        <main id="dcis-main" class="dcis-main container py-4" tabindex="-1">
            @if(frame.notice() != null)
                <%-- The notification of a redirect, for example a page that needs a login or does not exist. Its text
                     comes from the bundles by a fixed code, never from the request. --%>
                <div class="alert alert-info alert-dismissible fade show d-flex flex-wrap align-items-center gap-2 dcis-notice"
                     role="status" aria-live="polite" data-dcis-notice="${frame.notice().code()}">
                    <i class="bi bi-info-circle" aria-hidden="true"></i>
                    <span>${t.text(frame.notice().key())}</span>
                    @if(frame.notice() == Notice.LOGIN_REQUIRED && !frame.signedIn())
                        <a class="btn btn-sm btn-primary" href="${frame.loginUrl()}"><i class="bi bi-key-fill me-1" aria-hidden="true"></i>${t.text("nav.login")}</a>
                    @endif
                    <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="${t.text("notice.close")}"></button>
                </div>
            @endif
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
<script src="${frame.ctx()}/js/dcis.js"></script>
</body>
</html>
