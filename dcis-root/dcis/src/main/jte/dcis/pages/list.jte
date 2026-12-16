<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("list.title"), content = @`
    <h1 class="h4 mb-4"><i class="bi bi-list me-2"></i>${t.text("list.heading")}</h1>

    <form method="get" action="${view.frame().listUrl()}" class="dcis-filter row g-2 align-items-end mb-4"
          hx-get="${view.frame().listUrl()}" hx-target="#dcis-results" hx-swap="outerHTML" hx-push-url="true">
        <div class="col-12 col-md-4">
            <label class="form-label" for="filter-q">${t.text("list.filter.name")}</label>
            <input class="form-control" id="filter-q" name="q" type="text" value="${view.q()}">
        </div>
        <div class="col-6 col-md-3">
            <label class="form-label" for="filter-cosm">${t.text("list.filter.cosm")}</label>
            <select class="form-select" id="filter-cosm" name="cosm">
                <option value="">${t.text("list.filter.any")}</option>
                @for(var option : view.cosms())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="col-6 col-md-3">
            <label class="form-label" for="filter-clearance">${t.text("list.filter.clearance")}</label>
            <select class="form-select" id="filter-clearance" name="clearance">
                <option value="">${t.text("list.filter.any")}</option>
                @for(var option : view.clearances())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="col-12 col-md-2">
            <div class="form-check">
                <input class="form-check-input" id="filter-retired" name="includeRetired" type="checkbox" value="true" checked="${view.includeRetired()}">
                <label class="form-check-label" for="filter-retired">${t.text("list.filter.retired")}</label>
            </div>
        </div>
        <div class="col-12 d-flex gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-search me-1"></i>${t.text("list.filter.search")}</button>
            <a class="btn btn-outline-secondary" href="${view.frame().listUrl()}">${t.text("list.filter.reset")}</a>
        </div>
    </form>

    <div class="visually-hidden" aria-live="polite" id="dcis-status"></div>
    @template.dcis.fragments.results(view = view)
`)
