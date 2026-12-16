<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ErrorView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text(view.title()), content = @`
    <h1 class="h4 mb-3">${t.text(view.title())}</h1>
    <p>${t.text(view.text())}</p>
    <a class="btn btn-outline-secondary" href="${view.frame().listUrl()}">${t.text("action.back")}</a>
`)
