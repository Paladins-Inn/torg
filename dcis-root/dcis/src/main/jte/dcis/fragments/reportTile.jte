<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A report as tile: the list of the reports, the Reports tab of a commander and of a note, and the Briefings tab of an
     operative. The image of the report, or else that of its note, is shown when there is one; the type is named by a badge with icon and text.
     locked: the tile of a deleted entry that the viewer may not open (only managers read deleted entries, ADR-007):
     with JavaScript the link sends an HTMX request instead of loading the page, so the page stays and shows the toast
     not-found with an error mark at the link; without JavaScript the link leads back with the toast (web-home.adoc). --%>
@param de.paladinsinn.torg.dcis.web.model.ActivityView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param boolean locked = false

<div class="dcis-tile dcis-activity-tile dcis-activity-report card position-relative">
    @template.dcis.fragments.tileImage(image = tile.image())
    <div class="card-body">
        <div class="mb-1">
            <span class="badge dcis-badge-report"><i class="bi bi-file-earmark-text me-1" aria-hidden="true"></i>${tile.typeLabel()}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}" hx-get="${locked ? tile.url() : null}" hx-swap="${locked ? "none" : null}" hx-push-url="${locked ? "false" : null}">${tile.name()}</a></h3>
        @template.dcis.fragments.ced(t = t, ced = tile.ced(), label = t.text("reports.date"), date = tile.date())
        <div class="small text-muted">${tile.factionLabel()}</div>
        @if(tile.statusLabel() != null)
            <div class="small mt-1"><span class="${tile.statusCss()}"><span class="visually-hidden">${t.text("participation.label")}: </span>${tile.statusLabel()}</span></div>
        @endif
        @if(tile.successLabel() != null)
            <div class="small mt-1"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("activity.success", tile.successLabel())}</div>
        @endif
        @if(tile.crossFaction())
            <div class="small text-warning-emphasis"><i class="bi bi-exclamation-triangle me-1" aria-hidden="true"></i>${t.text("activity.cross-faction", tile.factionLabel())}</div>
        @endif
        @template.dcis.fragments.activityRating(tile = tile, t = t)
    </div>
</div>
