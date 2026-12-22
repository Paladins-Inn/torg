<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A note to operatives without an image, marked by an envelope icon and a text badge. --%>
@param de.paladinsinn.torg.dcis.web.model.NoteTile tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<a class="dcis-tile dcis-note-tile card text-decoration-none" href="${tile.url()}">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-envelope-paper me-1" aria-hidden="true"></i>${t.text("nto.badge")}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1">${tile.name()}</h3>
        <div class="small">${t.text("nto.tile.published", tile.published())}</div>
        <div class="small text-muted">${tile.validity()}</div>
        <div class="small mt-1">
            @for(var faction : tile.factions())
                <span class="badge text-bg-light border">${faction}</span>
            @endfor
        </div>
    </div>
</a>
