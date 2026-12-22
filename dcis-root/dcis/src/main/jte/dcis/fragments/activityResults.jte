<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The briefings and reports of an operative or a commander as tiles without an image. Paging loads this fragment with
     HTMX; without JavaScript the links of the commander page still work. --%>
@param de.paladinsinn.torg.dcis.web.model.ActivityListView view

!{var t = view.t();}
<div id="dcis-activities">
    @if(view.mayIncludeDeleted())
        <a class="btn btn-sm btn-outline-secondary mb-3" href="${view.url() + "?includeDeleted=" + !view.includeDeleted()}"
           hx-get="${view.url() + "?includeDeleted=" + !view.includeDeleted()}" hx-target="#dcis-activities" hx-swap="outerHTML">
            ${view.includeDeleted() ? t.text("filter.hide-deleted") : t.text("filter.include-deleted")}
        </a>
    @endif
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("activity.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.tiles())
                <div>
                    @template.dcis.fragments.activityTile(tile = tile, t = t)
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
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-activities")
</div>
