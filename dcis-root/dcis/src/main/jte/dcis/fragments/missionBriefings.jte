<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The briefings of a mission as tiles, with the switch to the calendar. The detail page of the mission renders it
     in the Briefings tab; the switch swaps it with HTMX. --%>
@param de.paladinsinn.torg.dcis.web.model.MissionBriefingsView view

!{var t = view.t();}
<div id="${view.id()}" data-announce="${t.text("briefing.list.found", view.tiles().size())}">
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <div class="ms-auto">
            @template.dcis.fragments.viewToggle(t = t, calendar = false, listUrl = view.listUrl(),
                calendarUrl = view.calendarUrl(), hxTarget = "#" + view.id())
        </div>
    </div>
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("mission.briefings.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var tile : view.tiles())
                @template.dcis.fragments.briefingTile(tile = tile, t = t)
            @endfor
        </div>
    @endif
</div>
