<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ErrorView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text(view.title()), content = @`
    <h1 class="h4 mb-3">${t.text(view.title())}</h1>
    <%-- The message is a toast too (messages.js, ADR-024); it stays in the page, which has no other content. --%>
    <div hidden data-torg-message="warning" data-torg-message-title="${t.text(view.title())}">${t.text(view.text())}</div>
    <p>${t.text(view.text())}</p>
    <a class="btn btn-outline-secondary" href="${view.backUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${t.text("action.back")}</a>
`)
