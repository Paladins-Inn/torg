<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.NoteListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("nto.list.title"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-envelope-paper me-2" aria-hidden="true"></i>${t.text("nto.list.title")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            @if(view.canCreate())
                <a class="btn btn-primary" href="${view.newUrl()}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("nto.action.new")}</a>
            @endif
        </div>
    </div>

    <form method="get" action="${view.listUrl()}" class="dcis-filter row g-2 align-items-end mb-4"
          hx-get="${view.listUrl()}" hx-target="#dcis-results" hx-swap="outerHTML" hx-push-url="true">
        <div class="col-12 col-md-5">
            <label class="form-label" for="filter-q">${t.text("list.filter.name")}</label>
            <input class="form-control" id="filter-q" name="q" type="text" value="${view.q()}">
        </div>
        @if(view.mayIncludeDeleted())
            <div class="col-12 col-md-3">
                <div class="form-check">
                    <input class="form-check-input" id="filter-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                    <label class="form-check-label" for="filter-deleted">${t.text("list.filter.deleted")}</label>
                </div>
            </div>
        @endif
        <div class="col-12 d-flex gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("list.filter.search")}</button>
            <a class="btn btn-outline-secondary" href="${view.listUrl()}">${t.text("list.filter.reset")}</a>
        </div>
    </form>

    <div class="visually-hidden" aria-live="polite" id="dcis-status"></div>
    @template.dcis.fragments.noteResults(view = view)
`)
