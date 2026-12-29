<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The briefings and reports of an operative or a commander as tiles without an image. Paging loads this fragment with
     HTMX; without JavaScript the links of the commander page still work. A list of briefings offers the switch to its
     calendar. --%>
@param de.paladinsinn.torg.dcis.web.model.ActivityListView view

!{var t = view.t();}
<div id="${view.id()}">
    @if(view.mayIncludeDeleted() || view.calendarUrl() != null)
        <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
            @if(view.mayIncludeDeleted())
                <a class="btn btn-sm btn-outline-secondary" id="${view.id()}-deleted" href="${view.url() + "?includeDeleted=" + !view.includeDeleted()}"
                   hx-get="${view.url() + "?includeDeleted=" + !view.includeDeleted()}" hx-target="#${view.id()}" hx-swap="outerHTML">
                    <i class="bi bi-trash me-1" aria-hidden="true"></i>${view.includeDeleted() ? t.text("filter.hide-deleted") : t.text("filter.include-deleted")}
                </a>
            @endif
            @if(view.calendarUrl() != null)
                <div class="ms-auto">
                    @template.dcis.fragments.viewToggle(t = t, calendar = false, listUrl = view.url(),
                        calendarUrl = view.calendarUrl(), hxTarget = "#" + view.id())
                </div>
            @endif
        </div>
    @endif
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("activity.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.tiles())
                <div>
                    @template.dcis.fragments.activityTile(tile = tile, t = t, locked = tile.deleted() && !view.manager())
                    @if(tile.deleted() && view.mayIncludeDeleted())
                        <form method="post" action="${tile.url()}/restore" class="mt-1">
                            @if(view.csrf() != null)<input type="hidden" name="${view.csrf().parameterName()}" value="${view.csrf().token()}">@endif
                            <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}</button>
                        </form>
                    @endif
                </div>
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#" + view.id())
</div>
