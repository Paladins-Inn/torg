<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The factions of one page (ADR-043): part of the list page and the answer to the HTMX paging requests. --%>
@param de.paladinsinn.torg.dcis.web.model.FactionListView view

!{var t = view.frame().t();}
<div id="dcis-factions" data-announce="${t.text("factions.list.found", view.paging().total())}">
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("factions.list.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var row : view.rows())
                @template.dcis.fragments.factionTile(tile = row, t = t)
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-factions", hxPushUrl = true)
</div>
