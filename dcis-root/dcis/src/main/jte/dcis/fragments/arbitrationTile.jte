<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- An arbitration as tile (ADR-060): the tiles view of the list of the arbitrations. The whole tile is the link to the
     detail page. --%>
@param de.paladinsinn.torg.dcis.web.model.ArbitrationRow tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="dcis-tile dcis-arbitration-tile card position-relative">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-bank me-1" aria-hidden="true"></i>${tile.subject()}</span>
            <span class="badge ${tile.statusCss()} ms-1">${tile.status()}</span>
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.name()}</a></h3>
        <p class="small mb-0">${t.text("arbitration.tile.judge", tile.judge())}</p>
        <p class="small mb-0 text-muted">${t.text("arbitration.tile.created", tile.created())}</p>
    </div>
</div>
