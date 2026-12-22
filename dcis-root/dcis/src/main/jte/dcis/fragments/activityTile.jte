<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A briefing or a report without an image. The type is named by a badge with icon and text. --%>
@param de.paladinsinn.torg.dcis.web.model.ActivityView tile
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

<a class="dcis-tile dcis-activity-tile dcis-activity-${tile.type()} card text-decoration-none" href="${tile.url()}">
    <div class="card-body">
        <div class="mb-1">
            <span class="badge ${"report".equals(tile.type()) ? "dcis-badge-report" : "text-bg-dark"}">
                @if("report".equals(tile.type()))
                    <i class="bi bi-file-earmark-text me-1" aria-hidden="true"></i>
                @else
                    <i class="bi bi-megaphone me-1" aria-hidden="true"></i>
                @endif
                ${tile.typeLabel()}
            </span>
            @if(tile.deleted())<span class="badge text-bg-secondary ms-1">${t.text("activity.deleted")}</span>@endif
        </div>
        <h3 class="h6 card-title mb-1">${tile.name()}</h3>
        <div class="small">${tile.date()}</div>
        @if(tile.location() != null)
            <div class="small text-muted"><i class="bi bi-geo-alt me-1" aria-hidden="true"></i>${tile.location()}</div>
        @endif
        @if(tile.statusLabel() != null)
            <div class="small mt-1"><span class="${tile.statusCss()}"><span class="visually-hidden">${t.text("participation.label")}: </span>${tile.statusLabel()}</span></div>
        @endif
        @if(tile.successLabel() != null)
            <div class="small mt-1"><i class="bi bi-trophy me-1" aria-hidden="true"></i>${t.text("activity.success", tile.successLabel())}</div>
        @endif
        @if(tile.crossFaction())
            <div class="small text-warning-emphasis"><i class="bi bi-exclamation-triangle me-1" aria-hidden="true"></i>${t.text("activity.cross-faction", tile.factionLabel())}</div>
        @endif
    </div>
</a>
