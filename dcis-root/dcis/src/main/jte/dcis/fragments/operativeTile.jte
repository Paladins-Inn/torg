<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.Tile tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<a class="dcis-tile card text-decoration-none" href="${tile.url()}">
    @template.dcis.fragments.portrait(image = tile.portrait(), alt = t.text("portrait.alt", tile.name()),
        use = de.paladinsinn.torg.dcis.web.model.ImageUse.PORTRAIT_TILE, cssClass = "dcis-portrait-thumb")
    <div class="card-body">
        <h3 class="h6 card-title mb-1">${tile.name()}
            @if(tile.retired())<span class="badge text-bg-secondary ms-1">${t.label("status", "retired")}</span>@endif
        </h3>
        <div class="small">${tile.clearance()}</div>
        <div class="small">@template.dcis.fragments.cosmBadge(cosm = tile.cosm())</div>
        @if(tile.occupation() != null)
            <div class="small text-muted">${tile.occupation()}</div>
        @endif
    </div>
</a>
