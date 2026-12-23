<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.FactionListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("factions.list.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-flag me-2" aria-hidden="true"></i>${t.text("factions.list.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            @if(view.canCreate())
                <a class="btn btn-primary" href="${view.frame().newFactionUrl()}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("factions.action.new")}</a>
            @endif
        </div>
    </div>

    <div class="visually-hidden" aria-live="polite" id="dcis-status"></div>
    @template.dcis.fragments.factionResults(view = view)
`)
