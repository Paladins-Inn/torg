<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The layout of the shared profile pages of torg-security in the page frame of CEN (ADR-064, ADR-065):
     torg.security.web.layout-view = cen/layout/userProfile. HTMX loads the tabs and the pages of the lists (ADR-021), and
     Bootstrap switches the tabs and opens the confirmation dialogs. cen-profile.js announces the
     number of the profiles found. The page renders the CSRF token as meta elements, and /torg/js/csrf.js of torg-security
     adds it to every HTMX request that changes something (ADR-020); the forms keep their hidden field. --%>
@param de.paladinsinn.torg.core.security.web.UserProfilePage page

!{var frame = de.paladinsinn.torg.cen.web.profile.ProfileLayout.frame(page);}
!{var csrf = de.paladinsinn.torg.cen.web.profile.ProfileLayout.csrf();}
@template.cen.layout.page(frame = frame, content = @`
    <div class="cen-admin cen-profile">
        @template.torg.user-profile.page(page = page)
    </div>
`, head = @`
    @if(csrf != null)
        <meta name="_csrf" content="${csrf.getToken()}">
        <meta name="_csrf_header" content="${csrf.getHeaderName()}">
        <meta name="_csrf_parameter" content="${csrf.getParameterName()}">
    @endif
`, scripts = @`
    <script src="${frame.ctx()}/webjars/htmx.org/dist/htmx.min.js" defer></script>
    <script src="${frame.ctx()}/torg/js/csrf.js" defer></script>
    <script src="${frame.ctx()}/js/cen-profile.js" defer></script>
`)
