<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The admin pages of the system information (ADR-059): the sub menu and one of the shared fragments of torg-content
     (detail, form, history). Only the role ADMIN reaches them; the notifications are toasts of the frame. --%>
@param de.paladinsinn.torg.dcis.web.model.SystemInformationPageView view

!{var t = view.frame().t();}
!{var text = view.text();}
@template.dcis.layout.page(frame = view.frame(), title = view.heading(), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-3">
        <h1 class="h4 mb-0"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${view.heading()}</h1>
    </div>
    <nav class="mb-4" aria-label="${view.heading()}">
        <ul class="nav nav-pills gap-1">
            <li class="nav-item"><a class="nav-link${view.active().equals("current") ? " active" : ""}" href="${view.currentUrl()}" aria-current="${view.active().equals("current") ? "page" : null}">${text.apply("system-information.title.current")}</a></li>
            <li class="nav-item"><a class="nav-link${view.active().equals("history") ? " active" : ""}" href="${view.historyUrl()}" aria-current="${view.active().equals("history") ? "page" : null}">${text.apply("system-information.action.history")}</a></li>
            <li class="nav-item"><a class="nav-link${view.active().equals("new") ? " active" : ""}" href="${view.newUrl()}" aria-current="${view.active().equals("new") ? "page" : null}">${text.apply("system-information.action.new")}</a></li>
        </ul>
    </nav>

    @if(view.detail() != null)
        @template.torg.system-information.detail(view = view.detail(), text = text)
    @elseif(view.form() != null)
        @template.torg.system-information.form(form = view.form(), text = text)
    @elseif(view.rows() != null)
        @template.torg.system-information.history(rows = view.rows(), text = text, pager = view.paging() == null ? null : @`
            @template.dcis.fragments.paging(paging = view.paging(), t = t)
        `)
    @else
        <p class="text-body-secondary">${text.apply("system-information.empty.current")}</p>
        <a class="btn btn-primary" href="${view.newUrl()}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${text.apply("system-information.action.new")}</a>
    @endif
`)
