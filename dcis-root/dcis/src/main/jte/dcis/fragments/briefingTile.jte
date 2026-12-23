<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A briefing as tile without an image: the list of the briefings, the Briefings tab of a mission, the Missions tab of a
     commander, and the Briefings tab of an operative. The commander is linked outside of the tile link, so no link sits
     inside a link. A briefing shown as activity of an operative adds the participation status (activity). --%>
@param de.paladinsinn.torg.dcis.web.model.BriefingTileView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.dcis.web.model.ActivityView activity = null

<div class="dcis-tile dcis-activity-tile dcis-activity-briefing card position-relative">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-megaphone me-1" aria-hidden="true"></i>${t.text("activity.type.briefing")}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.name()}</a></h3>
        <div class="small">${tile.date()}</div>
        @if(tile.location() != null)
            <div class="small text-muted"><i class="bi bi-geo-alt me-1" aria-hidden="true"></i>${tile.location()}</div>
        @endif
        <div class="small text-muted">${tile.factionLabel()}</div>
        @if(tile.openPlaces() != null)
            <div class="small"><i class="bi bi-people me-1" aria-hidden="true"></i>${t.text("briefing.openPlaces")}: ${tile.openPlaces()}</div>
        @endif
        @if(tile.commander() != null)
            <div class="small position-relative dcis-over-link"><i class="bi bi-person-gear me-1" aria-hidden="true"></i>${t.text("briefing.commander")}: <a href="${tile.commanderUrl()}">${tile.commander()}</a></div>
        @endif
        @if(activity != null && activity.statusLabel() != null)
            <div class="small mt-1"><span class="${activity.statusCss()}"><span class="visually-hidden">${t.text("participation.label")}: </span>${activity.statusLabel()}</span></div>
        @endif
        @if(activity != null && activity.crossFaction())
            <div class="small text-warning-emphasis"><i class="bi bi-exclamation-triangle me-1" aria-hidden="true"></i>${t.text("activity.cross-faction", activity.factionLabel())}</div>
        @endif
    </div>
</div>
