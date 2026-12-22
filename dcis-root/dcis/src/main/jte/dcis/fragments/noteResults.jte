<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.NoteListView view

!{var t = view.frame().t();}
<div id="dcis-results" data-announce="${t.text("nto.list.found", view.total())}">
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
    <nav class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="${t.text("list.paging")}">
        @if(view.previousUrl() != null)
            <a class="btn btn-outline-secondary btn-sm" href="${view.previousUrl()}"
               hx-get="${view.previousUrl()}" hx-target="#dcis-results" hx-swap="outerHTML" hx-push-url="true">
                <i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}
            </a>
        @else
            <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</span>
        @endif
        <span>${t.text("list.page-of", view.page(), view.pages())}</span>
        @if(view.nextUrl() != null)
            <a class="btn btn-outline-secondary btn-sm" href="${view.nextUrl()}"
               hx-get="${view.nextUrl()}" hx-target="#dcis-results" hx-swap="outerHTML" hx-push-url="true">
                ${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i>
            </a>
        @else
            <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></span>
        @endif
    </nav>
</div>
