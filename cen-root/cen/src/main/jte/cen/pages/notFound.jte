<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A page of the readers that does not exist or is not released (ADR-065), in the frame of the site. --%>
@param de.paladinsinn.torg.cen.web.NotFoundPage page

!{var t = page.frame().t();}
@template.cen.layout.page(frame = page.frame(), content = @`
    <h1 class="cen-page-title">${page.frame().title()}</h1>
    <p>${t.text("not-found.text")}</p>
    <p><a href="${page.frame().homeUrl()}">${t.text("not-found.home")}</a></p>
`)
