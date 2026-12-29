<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A decision point as tile (ADR-062): the list of the decision points and the home page. It shows the image, the
     name, the short description, the target time, the factions, and the state. --%>
@param de.paladinsinn.torg.dcis.web.model.DecisionPointTileView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="dcis-tile dcis-decision-point-tile card position-relative" data-state="${tile.state()}">
    @template.dcis.fragments.tileImage(image = tile.image())
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-signpost-split me-1" aria-hidden="true"></i>${t.text("decision-point.badge")}</span>
            <span class="badge ${tile.state().equals("rated") ? "text-bg-success" : tile.state().equals("due") ? "text-bg-warning" : "text-bg-secondary"} ms-1">${tile.stateLabel()}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.name()}</a></h3>
        @if(tile.shortDescription() != null)
            <p class="small mb-1">${tile.shortDescription()}</p>
        @endif
        @template.dcis.fragments.ced(t = t, ced = tile.ced(), label = t.text("decision-point.target"), date = tile.target())
        <div class="small text-muted">${tile.factions()}</div>
    </div>
</div>
