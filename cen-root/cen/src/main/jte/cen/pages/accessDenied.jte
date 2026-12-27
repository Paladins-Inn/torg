<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The answer to a request that the user may not make (ADR-065), in the frame of the site: the reason, the way to a
     role, and the links to the main page and to the own profile. It never says whether the requested object exists. --%>
@param de.paladinsinn.torg.cen.web.AccessDeniedPage page

!{var t = page.frame().t();}
@template.cen.layout.page(frame = page.frame(), content = @`
    <h1 class="cen-page-title">${page.frame().title()}</h1>
    <p>${t.text("access-denied.text")}</p>
    <p>${t.text("access-denied.role")}</p>
    <ul>
        <li><a href="${page.frame().homeUrl()}">${t.text("access-denied.home")}</a></li>
        @if(page.profileUrl() != null)
            <li><a href="${page.profileUrl()}">${t.text("access-denied.profile")}</a></li>
        @endif
    </ul>
`)
