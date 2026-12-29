<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A mission as tile: the list of the missions and the tile beside the briefing form and the briefing detail page. The
     title image is shown only when the mission has one. --%>
@param de.paladinsinn.torg.dcis.web.model.MissionTileView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="dcis-tile dcis-mission-tile card position-relative">
    @template.dcis.fragments.tileImage(image = tile.image())
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-map me-1" aria-hidden="true"></i>${t.text("mission.badge")}</span>
            @if(tile.published())<span class="badge text-bg-success ms-1">${t.text("mission.published")}</span>@else<span class="badge text-bg-secondary ms-1">${t.text("mission.draft")}</span>@endif
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.name()}</a></h3>
        @template.dcis.fragments.ced(t = t, ced = tile.ced(), label = t.text("mission.start"), date = tile.start())
        @if(tile.factions() != null && !tile.factions().isEmpty())
            <div class="small text-muted">${tile.factions()}</div>
        @endif
    </div>
</div>
