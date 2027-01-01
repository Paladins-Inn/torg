<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A briefing as tile with the image of its mission: the list of the briefings, the Briefings tab of a mission, the Missions tab of a
     commander, and the Briefings tab of an operative. The commander is linked outside of the tile link, so no link sits
     inside a link. A briefing shown as activity of an operative adds the participation status (activity).
     locked: the tile of a deleted entry that the viewer may not open (only managers read deleted entries, ADR-007):
     with JavaScript the link sends an HTMX request instead of loading the page, so the page stays and shows the toast
     not-found with an error mark at the link; without JavaScript the link leads back with the toast (web-home.adoc). --%>
@param de.paladinsinn.torg.dcis.web.model.BriefingTileView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.dcis.web.model.ActivityView activity = null
@param boolean locked = false

<div class="dcis-tile dcis-activity-tile dcis-activity-briefing card position-relative">
    @template.dcis.fragments.tileImage(image = tile.image())
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-megaphone me-1" aria-hidden="true"></i>${t.text("activity.type.briefing")}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}" hx-get="${locked ? tile.url() : null}" hx-swap="${locked ? "none" : null}" hx-push-url="${locked ? "false" : null}">${tile.name()}</a></h3>
        @template.dcis.fragments.ced(t = t, ced = tile.ced(), label = t.text("briefing.date"), date = tile.date())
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
        @if(activity != null)
            @template.dcis.fragments.activityRating(tile = activity, t = t, withSuccess = true)
        @endif
    </div>
</div>
