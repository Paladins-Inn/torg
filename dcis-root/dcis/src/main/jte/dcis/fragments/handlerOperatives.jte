<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The operatives a user profile controls, as the tiles of the operative list: the Operatives tab of the user profile.
     Paging loads this fragment with HTMX into the tab. --%>
@param de.paladinsinn.torg.dcis.web.model.OperativeTilesView view

!{var t = view.t();}
<div id="dcis-handler-operatives">
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("list.empty")}</p>
    @else
        <div class="dcis-tile-grid">
            @for(var tile : view.tiles())
                @template.dcis.fragments.operativeTile(tile = tile, t = t)
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-handler-operatives")
</div>
