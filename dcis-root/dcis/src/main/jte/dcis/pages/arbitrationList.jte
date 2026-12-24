<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The list of the arbitrations that the user may see (ADR-060): concluded arbitrations on request, deleted ones for
     ADMIN, JUDGE, and ORGA, a table or tiles. No create button: an arbitration starts from its subject, with the
     buttons "Request arbitration" on the pages of debriefs, reports, and arbitrations. --%>
@param de.paladinsinn.torg.dcis.web.model.ArbitrationListView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("arbitration.list.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-bank me-2" aria-hidden="true"></i>${t.text("arbitration.list.heading")}</h1>
        <div class="dcis-page-actions ms-auto d-flex flex-wrap gap-2">
            <div class="btn-group btn-group-sm" role="group" aria-label="${t.text("view.label")}">
                <a class="btn btn-outline-secondary ${view.tiles() ? "" : "active"}" href="${view.listUrl()}"
                   aria-current="${view.tiles() ? "false" : "page"}"><i class="bi bi-list me-1" aria-hidden="true"></i>${t.text("view.list")}</a>
                <a class="btn btn-outline-secondary ${view.tiles() ? "active" : ""}" href="${view.tilesUrl()}"
                   aria-current="${view.tiles() ? "page" : "false"}"><i class="bi bi-grid me-1" aria-hidden="true"></i>${t.text("arbitration.view.tiles")}</a>
            </div>
        </div>
    </div>

    <p class="text-muted">${t.text("arbitration.list.hint")}</p>

    <form method="get" action="${view.action()}" class="row g-2 align-items-end mb-4"
          hx-get="${view.action()}" hx-target="#dcis-arbitrations" hx-swap="outerHTML" hx-push-url="true">
        @if(view.tiles())
            <input type="hidden" name="view" value="tiles">
        @endif
        <div class="col-sm-4">
            <div class="form-check">
                <input class="form-check-input" type="checkbox" id="arb-concluded" name="includeConcluded" value="true"
                       checked="${view.includeConcluded()}">
                <label class="form-check-label" for="arb-concluded">${t.text("arbitration.filter.concluded")}</label>
            </div>
        </div>
        @if(view.mayIncludeDeleted())
            <div class="col-sm-4">
                <div class="form-check">
                    <input class="form-check-input" type="checkbox" id="arb-deleted" name="includeDeleted" value="true"
                           checked="${view.includeDeleted()}">
                    <label class="form-check-label" for="arb-deleted">${t.text("arbitration.filter.deleted")}</label>
                </div>
            </div>
        @endif
        <div class="col-sm-auto">
            <button type="submit" class="btn btn-outline-primary"><i class="bi bi-funnel me-1" aria-hidden="true"></i>${t.text("arbitration.filter.apply")}</button>
        </div>
    </form>

    @template.dcis.fragments.arbitrationResults(view = view)
`)
