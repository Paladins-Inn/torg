<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.DebriefListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("debrief.list.title"), content = @`
    <%-- No create button: a debrief is written from its briefing (briefing detail page). --%>
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-journal-check me-2" aria-hidden="true"></i>${t.text("debrief.list.heading")}</h1>
    </div>
    @if(view.mayIncludeDeleted())
        <form method="get" action="${view.frame().url("/debriefs")}" class="d-flex gap-3 align-items-end mb-4">
            <div class="form-check">
                <input class="form-check-input" id="filter-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                <label class="form-check-label" for="filter-deleted">${t.text("filter.include-deleted")}</label>
            </div>
            <button type="submit" class="btn btn-primary btn-sm"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("list.filter.search")}</button>
        </form>
    @endif
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("debrief.list.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.rows())
                <div>
                    @template.dcis.fragments.debriefTile(tile = tile, t = t, locked = tile.deleted() && !view.frame().manager())
                    @if(tile.restorable())
                        <form method="post" action="${tile.url()}/restore" class="mt-1">
                            @if(view.frame().csrf() != null)<input type="hidden" name="${view.frame().csrf().parameterName()}" value="${view.frame().csrf().token()}">@endif
                            <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}<span class="visually-hidden"> ${tile.briefing()}</span></button>
                        </form>
                    @endif
                </div>
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t)
`)
