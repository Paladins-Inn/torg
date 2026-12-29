<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A debrief as tile without an image: the list of the debriefs. The title is the mission of the briefing.
     locked: the tile of a deleted entry that the viewer may not open (only managers read deleted entries, ADR-007):
     with JavaScript the link sends an HTMX request instead of loading the page, so the page stays and shows the toast
     not-found with an error mark at the link; without JavaScript the link leads back with the toast (web-home.adoc). --%>
@param de.paladinsinn.torg.dcis.web.model.DebriefListView.Row tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param boolean locked = false

<div class="dcis-tile dcis-activity-tile dcis-debrief-tile card position-relative">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-journal-check me-1" aria-hidden="true"></i>${t.text("debrief.badge")}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}" hx-get="${locked ? tile.url() : null}" hx-swap="${locked ? "none" : null}" hx-push-url="${locked ? "false" : null}">${tile.briefing()}</a></h3>
        @template.dcis.fragments.ced(t = t, ced = tile.ced(), label = t.text("briefing.date"), date = tile.date())
        @if(tile.success() != null)
            <div class="small mt-1"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("activity.success", tile.success())}</div>
        @endif
    </div>
</div>
