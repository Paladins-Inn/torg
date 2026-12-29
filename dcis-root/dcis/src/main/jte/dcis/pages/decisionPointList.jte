<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The decision points of the campaign as tiles (ADR-062). Readers who do not read everything see rated decision
     points only. --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointListView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("decision-point.list.title"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-signpost-split me-2" aria-hidden="true"></i>${t.text("decision-point.list.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            <a class="btn btn-outline-secondary" href="${view.frame().url("/history/timeline")}"><i class="bi bi-bar-chart-steps me-1" aria-hidden="true"></i>${t.text("decision-point.timeline.action")}</a>
            @if(view.canCreate())
                <a class="btn btn-primary" href="${view.frame().url("/history/new")}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("decision-point.action.new")}</a>
            @endif
        </div>
    </div>

    <form method="get" action="${view.frame().url("/history")}" class="row g-2 align-items-end mb-4">
        <div class="col-12 col-md-4">
            <label class="form-label" for="filter-q">${t.text("list.filter.name")}</label>
            <input class="form-control" id="filter-q" name="q" type="text" value="${view.q()}">
        </div>
        <div class="col-12 col-md-3">
            <label class="form-label" for="filter-faction">${t.text("decision-point.factions")}</label>
            <select class="form-select" id="filter-faction" name="faction">
                @for(var option : view.factions())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        <div class="col-12 col-md-2">
            <label class="form-label" for="filter-state">${t.text("decision-point.state")}</label>
            <select class="form-select" id="filter-state" name="state">
                @for(var option : view.states())
                    <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                @endfor
            </select>
        </div>
        @if(view.mayIncludeDeleted())
            <div class="col-12 col-md-3">
                <div class="form-check">
                    <input class="form-check-input" id="filter-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                    <label class="form-check-label" for="filter-deleted">${t.text("filter.include-deleted")}</label>
                </div>
            </div>
        @endif
        <div class="col-12 d-flex gap-2">
            <button type="submit" class="btn btn-primary"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("list.filter.search")}</button>
            <a class="btn btn-outline-secondary" href="${view.frame().url("/history")}"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("list.filter.reset")}</a>
        </div>
    </form>

    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("decision-point.list.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.tiles())
                <div>
                    @template.dcis.fragments.decisionPointTile(tile = tile, t = t)
                    @if(tile.deleted() && view.canCreate())
                        <form method="post" action="${tile.url()}/restore" class="mt-1">
                            @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                            <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}<span class="visually-hidden"> ${tile.name()}</span></button>
                        </form>
                    @endif
                </div>
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t)
`)
