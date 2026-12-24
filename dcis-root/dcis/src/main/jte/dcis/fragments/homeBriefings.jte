<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The briefings with open places on the home page as tiles, the earliest first, with the switch to the calendar and
     the paging. The switch and the paging swap this element with HTMX; without JavaScript they are plain links. --%>
@param de.paladinsinn.torg.dcis.web.model.HomeBriefingsView view

!{var t = view.t();}
<div id="${view.id()}" data-announce="${t.text("briefing.list.found", view.paging().total())}">
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <div class="ms-auto">
            @template.dcis.fragments.viewToggle(t = t, calendar = false, listUrl = view.listUrl(),
                calendarUrl = view.calendarUrl(), hxTarget = "#" + view.id())
        </div>
    </div>
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("home.empty.briefings")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.tiles())
                @template.dcis.fragments.briefingTile(tile = tile, t = t)
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#" + view.id())
</div>
