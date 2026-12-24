<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.BriefingListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("briefing.list.title"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("briefing.list.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            @template.dcis.fragments.viewToggle(t = t, calendar = false, listUrl = view.frame().url("/briefings"),
                calendarUrl = view.frame().url("/briefings/calendar"))
            @if(view.canCreate())
                <a class="btn btn-primary" href="${view.frame().url("/briefings/new")}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("briefing.action.new")}</a>
            @endif
        </div>
    </div>

    <form method="get" action="${view.frame().url("/briefings")}" class="d-flex flex-wrap gap-3 align-items-end mb-4">
        <div class="form-check">
            <input class="form-check-input" id="filter-mine" name="mine" type="checkbox" value="true" checked="${view.mine()}">
            <label class="form-check-label" for="filter-mine">${t.text("briefing.filter.mine")}</label>
        </div>
        @if(view.mayIncludeDeleted())
            <div class="form-check">
                <input class="form-check-input" id="filter-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
                <label class="form-check-label" for="filter-deleted">${t.text("filter.include-deleted")}</label>
            </div>
        @endif
        <button type="submit" class="btn btn-primary btn-sm"><i class="bi bi-search me-1" aria-hidden="true"></i>${t.text("list.filter.search")}</button>
    </form>

    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("briefing.list.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.tiles())
                <div>
                    @template.dcis.fragments.briefingTile(tile = tile, t = t, locked = tile.deleted() && !view.frame().manager())
                    @if(tile.deleted() && view.restorable().contains(tile.url()))
                        <form method="post" action="${tile.url()}/restore" class="mt-1">
                            @if(view.frame().csrf() != null)<input type="hidden" name="${view.frame().csrf().parameterName()}" value="${view.frame().csrf().token()}">@endif
                            <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                        </form>
                    @endif
                </div>
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t)
`)
