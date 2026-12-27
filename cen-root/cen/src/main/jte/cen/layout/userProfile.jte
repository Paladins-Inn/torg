<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The layout of the shared profile pages of torg-security in the page frame of CEN (ADR-064, ADR-065):
     torg.security.web.layout-view = cen/layout/userProfile. HTMX loads the tabs and the pages of the lists (ADR-021), and
     Bootstrap switches the tabs and opens the confirmation dialogs. cen-profile.js announces the
     number of the profiles found. --%>
@param de.paladinsinn.torg.core.security.web.UserProfilePage page

!{var frame = de.paladinsinn.torg.cen.web.profile.ProfileLayout.frame(page);}
@template.cen.layout.page(frame = frame, content = @`
    <div class="cen-admin cen-profile">
        @template.torg.user-profile.page(page = page)
    </div>
`, scripts = @`
    <script src="${frame.ctx()}/webjars/htmx.org/dist/htmx.min.js" defer></script>
    <script src="${frame.ctx()}/js/cen-profile.js" defer></script>
`)
