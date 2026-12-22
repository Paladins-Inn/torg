<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.NoteListView view

!{var t = view.frame().t();}
<div id="dcis-results" data-announce="${t.text("nto.list.found", view.paging().total())}">
    <h2 class="h5 mb-3"><i class="bi bi-envelope-paper me-2" aria-hidden="true"></i>${t.text("nto.list.heading")}</h2>
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("nto.list.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-report-grid">
            @for(var tile : view.tiles())
                @template.dcis.fragments.noteTile(tile = tile, t = t)
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-results", hxPushUrl = true)
</div>
