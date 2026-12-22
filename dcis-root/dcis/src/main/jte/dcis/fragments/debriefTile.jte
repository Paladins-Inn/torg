<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A debrief as tile without an image: the list of the debriefs. The title is the mission of the briefing. --%>
@param de.paladinsinn.torg.dcis.web.model.DebriefListView.Row tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<div class="dcis-tile dcis-activity-tile dcis-debrief-tile card position-relative">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge text-bg-dark"><i class="bi bi-journal-check me-1" aria-hidden="true"></i>${t.text("debrief.badge")}</span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1"><a class="stretched-link text-decoration-none" href="${tile.url()}">${tile.briefing()}</a></h3>
        <div class="small">${tile.date()}</div>
        @if(tile.success() != null)
            <div class="small mt-1"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("activity.success", tile.success())}</div>
        @endif
    </div>
</div>
