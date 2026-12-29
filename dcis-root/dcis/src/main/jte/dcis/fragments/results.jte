<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ListView view

!{var t = view.frame().t();}
<div id="dcis-results" data-announce="${t.text("list.found", view.paging().total())}">
    <h2 class="h5 mb-3"><i class="bi bi-people me-2" aria-hidden="true"></i>${t.text("list.operatives")}</h2>
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("list.empty")}</p>
    @else
        <div class="dcis-tile-grid">
            @for(var tile : view.tiles())
                @template.dcis.fragments.operativeTile(tile = tile, t = t)
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-results", hxPushUrl = true)
</div>
